package com.eliteproperties.service;

import com.eliteproperties.dto.PageDto;
import com.eliteproperties.dto.UserDto;
import com.eliteproperties.entity.Property;
import com.eliteproperties.entity.Role;
import com.eliteproperties.entity.User;
import com.eliteproperties.exception.ApiException;
import com.eliteproperties.repository.*;
import com.eliteproperties.security.AuthPrincipal;
import jakarta.persistence.criteria.Predicate;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.eliteproperties.dto.AppointmentDto;
import com.eliteproperties.dto.PropertyDto;

/** Admin-only user moderation and dashboard statistics. */
@Service
public class AdminService {
    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");

    private final UserRepository users;
    private final PropertyRepository properties;
    private final AppointmentRepository appointments;
    private final EnquiryRepository enquiries;
    private final RefreshTokenRepository refreshTokens;
    private final ActivityLogService activity;
    private final String publicUrl;

    public AdminService(UserRepository users, PropertyRepository properties, AppointmentRepository appointments,
                        EnquiryRepository enquiries, RefreshTokenRepository refreshTokens, ActivityLogService activity,
                        @Value("${app.public-url}") String publicUrl) {
        this.users = users;
        this.properties = properties;
        this.appointments = appointments;
        this.enquiries = enquiries;
        this.refreshTokens = refreshTokens;
        this.activity = activity;
        this.publicUrl = publicUrl.replaceAll("/+$", "");
    }

    // ------------------------------------------------------------------ users

    public record UserQuery(String search, String status, String sortBy, String sortOrder, int page, int limit) {}

    @Transactional(readOnly = true)
    public Map<String, Object> listUsers(UserQuery q) {
        if (q.page() < 1 || q.limit() < 1 || q.limit() > 100) throw ApiException.badRequest("Invalid page", "page");
        Specification<User> spec = (r, cq, cb) -> {
            List<Predicate> p = new ArrayList<>();
            p.add(cb.equal(r.get("role"), Role.USER));
            p.add(cb.notEqual(r.get("status"), "deleted"));
            if (q.status() != null && !q.status().isBlank() && !"all".equals(q.status())) p.add(cb.equal(r.get("status"), q.status()));
            if (q.search() != null && !q.search().isBlank()) {
                String l = "%" + q.search().trim().toLowerCase() + "%";
                p.add(cb.or(cb.like(cb.lower(r.get("name")), l), cb.like(cb.lower(r.get("email")), l)));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
        String field = "name".equals(q.sortBy()) ? "name" : "createdAt";
        Sort sort = Sort.by("asc".equalsIgnoreCase(q.sortOrder()) ? Sort.Direction.ASC : Sort.Direction.DESC, field);
        Page<User> page = users.findAll(spec, PageRequest.of(q.page() - 1, q.limit(), sort));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("users", page.map(u -> UserDto.of(u, properties.countByOwnerId(u.getId()), appointments.countByUserId(u.getId()))).getContent());
        body.put("pagination", PageDto.of(page, q.page(), q.limit(), "totalUsers"));
        return body;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> userDetail(String id, int propertyPage, int appointmentPage) {
        User u = users.findById(id).orElseThrow(() -> ApiException.notFound("User not found"));
        Page<Property> props = properties.findAll((r, q, cb) -> cb.equal(r.get("owner").get("id"), id),
                PageRequest.of(Math.max(propertyPage, 1) - 1, 5, Sort.by(Sort.Direction.DESC, "createdAt")));
        var appts = appointments.findAll((r, q, cb) -> cb.equal(r.get("user").get("id"), id),
                PageRequest.of(Math.max(appointmentPage, 1) - 1, 5, Sort.by(Sort.Direction.DESC, "startsAt")));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("user", UserDto.of(u, properties.countByOwnerId(id), appointments.countByUserId(id)));
        body.put("properties", props.map(p -> PropertyDto.of(p, publicUrl, true)).getContent());
        body.put("appointments", appts.map(a -> AppointmentDto.of(a, publicUrl)).getContent());
        body.put("propertyPagination", PageDto.of(props, Math.max(propertyPage, 1), 5, null));
        body.put("appointmentPagination", PageDto.of(appts, Math.max(appointmentPage, 1), 5, null));
        return body;
    }

    private User moderatable(String id, Long expectedVersion, AuthPrincipal actor) {
        User u = users.findById(id).orElseThrow(() -> ApiException.notFound("User not found"));
        if (u.getRole() == Role.ADMIN) throw ApiException.forbidden("Administrator accounts cannot be moderated here");
        if (u.getId().equals(actor.userId())) throw ApiException.forbidden("You cannot moderate your own account");
        if (expectedVersion != null && expectedVersion != u.getVersion()) {
            throw ApiException.conflict("This account was changed by someone else. Refresh and try again.");
        }
        return u;
    }

    @Transactional
    public UserDto moderate(String id, String action, Long expectedVersion, String reason, Integer days, AuthPrincipal actor) {
        User u = moderatable(id, expectedVersion, actor);
        switch (action) {
            case "suspend" -> {
                int d = days == null ? 7 : days;
                if (d < 1 || d > 365) throw ApiException.badRequest("Suspension must be 1 to 365 days", "days");
                u.setStatus("suspended");
                u.setSuspendedUntil(Instant.now().plus(Duration.ofDays(d)));
                refreshTokens.revokeAllForUser(u.getId());
            }
            case "ban" -> {
                u.setStatus("banned");
                u.setSuspendedUntil(null);
                refreshTokens.revokeAllForUser(u.getId());
            }
            case "unban" -> {
                u.setStatus("active");
                u.setSuspendedUntil(null);
            }
            case "delete" -> {
                u.setStatus("deleted");
                refreshTokens.revokeAllForUser(u.getId());
            }
            default -> throw ApiException.badRequest("Unknown action", "action");
        }
        users.saveAndFlush(u);
        activity.record("USER_" + action.toUpperCase(), "user", id, reason);
        return UserDto.of(u);
    }

    @Transactional
    public Map<String, Object> bulkModerate(String action, List<String> ids, Map<String, Long> versions, String reason, Integer days, AuthPrincipal actor) {
        int ok = 0;
        List<String> failed = new ArrayList<>();
        for (String id : ids) {
            try {
                moderate(id, action, versions == null ? null : versions.get(id), reason, days, actor);
                ok++;
            } catch (ApiException e) {
                failed.add(id);
            }
        }
        return Map.of("success", true, "modified", ok, "failed", failed, "message", ok + " account(s) updated");
    }

    // ------------------------------------------------------------------ stats

    @Transactional(readOnly = true)
    public Map<String, Object> overview() {
        long pendingAppointments = appointments.countByStatus("pending");
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("totalProperties", properties.count());
        data.put("activeListings", properties.count((r, q, cb) -> cb.and(cb.equal(r.get("status"), "active"), cb.isNull(r.get("archivedAt")),
                cb.or(cb.isNull(r.get("expiresAt")), cb.greaterThan(r.get("expiresAt"), Instant.now())))));
        data.put("totalUsers", users.countByRoleAndStatusNot(Role.USER, "deleted"));
        data.put("pendingListings", properties.countByStatus("pending"));
        data.put("pendingAppointments", pendingAppointments);
        data.put("newEnquiries", enquiries.countByStatus("new"));
        data.put("avgPropertyPrice", Math.round(properties.averagePrice()));
        data.put("viewsData", weeklyRequests());
        return Map.of("success", true, "data", data);
    }

    /** Visit requests plus enquiries created on each of the last 7 days (India time). */
    private Map<String, Object> weeklyRequests() {
        List<String> labels = new ArrayList<>();
        List<Long> values = new ArrayList<>();
        LocalDate today = LocalDate.now(ZONE);
        for (int i = 6; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            Instant from = day.atStartOfDay(ZONE).toInstant();
            Instant to = day.plusDays(1).atStartOfDay(ZONE).toInstant();
            long a = appointments.count((r, q, cb) -> cb.and(cb.greaterThanOrEqualTo(r.get("createdAt"), from), cb.lessThan(r.get("createdAt"), to)));
            long e = enquiries.count((r, q, cb) -> cb.and(cb.greaterThanOrEqualTo(r.get("createdAt"), from), cb.lessThan(r.get("createdAt"), to)));
            labels.add(day.format(DateTimeFormatter.ofPattern("d MMM")));
            values.add(a + e);
        }
        return Map.of("labels", labels, "datasets", List.of(Map.of("label", "Requests", "data", values)), "timeZone", "Asia/Kolkata");
    }
}
