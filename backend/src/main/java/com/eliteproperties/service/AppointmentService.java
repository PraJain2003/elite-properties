package com.eliteproperties.service;

import com.eliteproperties.dto.AppointmentDto;
import com.eliteproperties.dto.PageDto;
import com.eliteproperties.entity.Appointment;
import com.eliteproperties.entity.Property;
import com.eliteproperties.entity.User;
import com.eliteproperties.exception.ApiException;
import com.eliteproperties.repository.AppointmentRepository;
import com.eliteproperties.repository.PropertyRepository;
import com.eliteproperties.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Property visit requests. Slots are fixed one-hour windows in India time. */
@Service
public class AppointmentService {
    public static final List<String> SLOTS = List.of("09:00", "10:00", "11:00", "14:00", "15:00", "16:00");
    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    private static final Map<String, Set<String>> TRANSITIONS = Map.of(
            "pending", Set.of("confirmed", "cancelled"),
            "confirmed", Set.of("completed", "cancelled"),
            "completed", Set.of(),
            "cancelled", Set.of());
    private static final List<String> OPEN = List.of("pending", "confirmed");

    public record Booking(String propertyId, String date, String time, String name, String email, String phone, String notes) {}

    private final AppointmentRepository appointments;
    private final PropertyRepository properties;
    private final UserRepository users;
    private final ActivityLogService activity;
    private final String publicUrl;

    public AppointmentService(AppointmentRepository appointments, PropertyRepository properties, UserRepository users,
                              ActivityLogService activity, @Value("${app.public-url}") String publicUrl) {
        this.appointments = appointments;
        this.properties = properties;
        this.users = users;
        this.activity = activity;
        this.publicUrl = publicUrl.replaceAll("/+$", "");
    }

    @Transactional
    public AppointmentDto schedule(Booking b, String userId) {
        if (!SLOTS.contains(b.time())) throw ApiException.badRequest("Choose one of the available time slots", "time");
        LocalDate date;
        try {
            date = LocalDate.parse(b.date());
        } catch (DateTimeParseException | NullPointerException e) {
            throw ApiException.badRequest("Invalid booking date", "date");
        }
        Instant start = LocalDateTime.of(date, java.time.LocalTime.parse(b.time())).atZone(ZONE).toInstant();
        if (!start.isAfter(Instant.now()) || start.isAfter(Instant.now().plusSeconds(366L * 86400))) {
            throw ApiException.badRequest("Choose a future date within one year", "date");
        }
        Property p = properties.findById(b.propertyId() == null ? "" : b.propertyId())
                .filter(x -> "active".equals(x.getStatus())).orElseThrow(() -> ApiException.notFound("Property not found"));
        if (appointments.existsByPropertyIdAndStartsAtAndStatusIn(p.getId(), start, OPEN)) {
            throw ApiException.conflict("That time slot is already requested. Please choose another.");
        }
        User user = userId == null ? null : users.findById(userId).orElse(null);
        String name = user != null && !notBlank(b.name()) ? user.getName() : b.name();
        String email = user != null && !notBlank(b.email()) ? user.getEmail() : b.email();
        if (!notBlank(name) || name.length() > 120) throw ApiException.badRequest("Name is required", "name");
        if (!notBlank(email) || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) throw ApiException.badRequest("Valid email is required", "email");
        if (!notBlank(b.phone()) || !b.phone().matches("^\\+?[\\d\\s()-]{7,30}$")) throw ApiException.badRequest("Valid phone is required", "phone");
        Appointment a = new Appointment();
        a.setProperty(p);
        a.setUser(user);
        a.setGuestName(name.trim());
        a.setGuestEmail(email.trim().toLowerCase());
        a.setGuestPhone(b.phone().trim());
        a.setDate(date);
        a.setTime(b.time());
        a.setStartsAt(start);
        a.setEndsAt(start.plusSeconds(3600));
        a.setNotes(b.notes() == null ? null : b.notes().substring(0, Math.min(b.notes().length(), 2000)));
        appointments.save(a);
        activity.record("APPOINTMENT_REQUESTED", "appointment", a.getId(), p.getTitle() + " on " + date + " " + b.time());
        return AppointmentDto.of(a, publicUrl);
    }

    private Specification<Appointment> spec(String userId, String status, String search) {
        return (r, q, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (userId != null) p.add(cb.equal(r.get("user").get("id"), userId));
            if (notBlank(status) && !"all".equalsIgnoreCase(status)) p.add(cb.equal(r.get("status"), status));
            if (notBlank(search)) {
                String l = "%" + search.trim().toLowerCase() + "%";
                p.add(cb.or(cb.like(cb.lower(r.get("guestName")), l), cb.like(cb.lower(r.get("guestEmail")), l),
                        cb.like(cb.lower(r.get("property").get("title")), l)));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
    }

    @Transactional(readOnly = true)
    public Map<String, Object> list(String userId, String status, String search, int page, int limit) {
        if (page < 1 || limit < 1 || limit > 100) throw ApiException.badRequest("Invalid page", "page");
        Page<Appointment> result = appointments.findAll(spec(userId, status, search),
                PageRequest.of(page - 1, limit, Sort.by(Sort.Direction.DESC, "startsAt")));
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String s : List.of("pending", "confirmed", "cancelled", "completed")) {
            counts.put(s, appointments.count(spec(userId, s, null)));
        }
        long upcoming = appointments.count(spec(userId, null, null).and((r, q, cb) ->
                cb.and(r.get("status").in(OPEN), cb.greaterThan(r.get("startsAt"), Instant.now()))));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("appointments", result.map(a -> AppointmentDto.of(a, publicUrl)).getContent());
        body.put("pagination", PageDto.of(result, page, limit, null));
        body.put("statusCounts", counts);
        body.put("upcomingCount", upcoming);
        return body;
    }

    @Transactional(readOnly = true)
    public AppointmentDto get(String id) {
        return AppointmentDto.of(find(id), publicUrl);
    }

    private Appointment find(String id) {
        return appointments.findById(id).orElseThrow(() -> ApiException.notFound("Appointment not found"));
    }

    @Transactional
    public AppointmentDto cancelOwn(String id, String userId, String reason, Long expectedVersion) {
        Appointment a = find(id);
        if (a.getUser() == null || !a.getUser().getId().equals(userId)) throw ApiException.notFound("Appointment not found");
        return transition(a, "cancelled", reason, expectedVersion);
    }

    @Transactional
    public AppointmentDto setStatus(String id, String status, String reason, Long expectedVersion) {
        return transition(find(id), status, reason, expectedVersion);
    }

    private AppointmentDto transition(Appointment a, String status, String reason, Long expectedVersion) {
        if (expectedVersion != null && expectedVersion != a.getVersion()) {
            throw ApiException.conflict("This appointment was changed by someone else. Refresh and try again.");
        }
        if (!TRANSITIONS.getOrDefault(a.getStatus(), Set.of()).contains(status)) {
            throw ApiException.badRequest("Cannot change an appointment from " + a.getStatus() + " to " + status, "status");
        }
        if ("completed".equals(status) && a.getEndsAt().isAfter(Instant.now())) {
            throw ApiException.badRequest("An appointment can only be completed after it ends", "status");
        }
        a.setStatus(status);
        if ("cancelled".equals(status)) a.setCancelReason(reason == null ? null : reason.substring(0, Math.min(reason.length(), 500)));
        appointments.saveAndFlush(a);
        activity.record("APPOINTMENT_" + status.toUpperCase(), "appointment", a.getId(), reason);
        return AppointmentDto.of(a, publicUrl);
    }

    @Transactional
    public AppointmentDto setMeetingLink(String id, String link, Long expectedVersion) {
        Appointment a = find(id);
        if (expectedVersion != null && expectedVersion != a.getVersion()) throw ApiException.conflict("This appointment was changed. Refresh and try again.");
        if (link == null || !link.matches("^https://[^\\s]{4,480}$")) throw ApiException.badRequest("Meeting link must be an https URL", "meetingLink");
        a.setMeetingLink(link);
        appointments.saveAndFlush(a);
        activity.record("APPOINTMENT_LINK_SET", "appointment", id, null);
        return AppointmentDto.of(a, publicUrl);
    }

    @Transactional
    public AppointmentDto feedback(String id, String userId, int rating, String comment) {
        Appointment a = find(id);
        if (a.getUser() == null || !a.getUser().getId().equals(userId)) throw ApiException.notFound("Appointment not found");
        if (!"completed".equals(a.getStatus())) throw ApiException.badRequest("Feedback is available after the visit", "status");
        if (rating < 1 || rating > 5) throw ApiException.badRequest("Rating must be 1 to 5", "rating");
        a.setFeedbackRating(rating);
        a.setFeedbackComment(comment);
        return AppointmentDto.of(appointments.save(a), publicUrl);
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
