package com.eliteproperties.service;

import com.eliteproperties.dto.LogDto;
import com.eliteproperties.dto.PageDto;
import com.eliteproperties.entity.ActivityLog;
import com.eliteproperties.repository.ActivityLogRepository;
import com.eliteproperties.security.AuthPrincipal;
import jakarta.persistence.criteria.Predicate;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** Records who did what. Writing a log entry must never break the action being logged. */
@Service
public class ActivityLogService {
    private static final Logger log = LoggerFactory.getLogger(ActivityLogService.class);
    public static final int EXPORT_LIMIT = 10_000;

    private final ActivityLogRepository repo;

    public ActivityLogService(ActivityLogRepository repo) {
        this.repo = repo;
    }

    /** Logs an action by the currently signed-in user (or "system" when nobody is signed in). */
    public void record(String action, String targetType, String targetId, String details) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthPrincipal p) {
            recordAs("ADMIN".equals(p.role()) ? "admin" : "user", p.userId(), p.email(), action, targetType, targetId, details);
        } else {
            recordAs("system", null, null, action, targetType, targetId, details);
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordAs(String actorType, String actorId, String actorEmail, String action,
                         String targetType, String targetId, String details) {
        try {
            ActivityLog l = new ActivityLog();
            l.setActorType(actorType);
            l.setActorId(actorId);
            l.setActorEmail(actorEmail);
            l.setAction(action);
            l.setTargetType(targetType);
            l.setTargetId(targetId);
            l.setDetails(details == null ? null : details.substring(0, Math.min(details.length(), 1000)));
            l.setIpAddress(clientIp());
            repo.save(l);
        } catch (RuntimeException e) {
            log.warn("Could not write activity log '{}': {}", action, e.getMessage());
        }
    }

    private static String clientIp() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes a) {
            HttpServletRequest r = a.getRequest();
            return r.getRemoteAddr();
        }
        return null;
    }

    public record Filter(String action, String targetType, String targetId, String actorType, String actorEmail,
                         String search, String startDate, String endDate) {}

    private Specification<ActivityLog> spec(Filter f) {
        return (root, q, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (notBlank(f.action())) p.add(cb.equal(root.get("action"), f.action()));
            if (notBlank(f.targetType())) p.add(cb.equal(root.get("targetType"), f.targetType()));
            if (notBlank(f.targetId())) p.add(cb.equal(root.get("targetId"), f.targetId()));
            if (notBlank(f.actorType())) p.add(cb.equal(root.get("actorType"), f.actorType()));
            if (notBlank(f.actorEmail())) p.add(cb.equal(cb.lower(root.get("actorEmail")), f.actorEmail().toLowerCase()));
            if (notBlank(f.search())) {
                String like = "%" + f.search().toLowerCase().replace("%", "") + "%";
                p.add(cb.or(cb.like(cb.lower(root.get("action")), like),
                        cb.like(cb.lower(root.get("actorEmail")), like),
                        cb.like(cb.lower(root.get("details")), like)));
            }
            if (notBlank(f.startDate())) {
                p.add(cb.greaterThanOrEqualTo(root.get("createdAt"), LocalDate.parse(f.startDate()).atStartOfDay().toInstant(ZoneOffset.UTC)));
            }
            if (notBlank(f.endDate())) {
                p.add(cb.lessThan(root.get("createdAt"), LocalDate.parse(f.endDate()).plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC)));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> list(Filter f, int page, int limit) {
        Page<ActivityLog> result = repo.findAll(spec(f), PageRequest.of(page - 1, limit, Sort.by(Sort.Direction.DESC, "createdAt")));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("logs", result.map(LogDto::of).getContent());
        body.put("pagination", PageDto.of(result, page, limit, null));
        return body;
    }

    /** Returns CSV text plus the totals used for the X-Export-* headers. */
    @Transactional(readOnly = true)
    public Export export(Filter f) {
        Page<ActivityLog> result = repo.findAll(spec(f), PageRequest.of(0, EXPORT_LIMIT, Sort.by(Sort.Direction.DESC, "createdAt")));
        StringBuilder sb = new StringBuilder("Time (UTC),Actor type,Actor,Action,Target type,Target ID,Details,IP\n");
        for (ActivityLog l : result.getContent()) {
            sb.append(csv(l.getCreatedAt().toString())).append(',').append(csv(l.getActorType())).append(',')
              .append(csv(l.getActorEmail())).append(',').append(csv(l.getAction())).append(',')
              .append(csv(l.getTargetType())).append(',').append(csv(l.getTargetId())).append(',')
              .append(csv(l.getDetails())).append(',').append(csv(l.getIpAddress())).append('\n');
        }
        return new Export(sb.toString(), result.getTotalElements(), result.getTotalElements() > EXPORT_LIMIT);
    }

    public record Export(String csv, long total, boolean truncated) {}

    /** Quotes a CSV cell and neutralises spreadsheet formulas (=, +, -, @). */
    static String csv(String v) {
        if (v == null) return "";
        String s = v.replace("\"", "\"\"");
        if (!s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0) s = "'" + s;
        return "\"" + s + "\"";
    }

    static Instant now() { return Instant.now(); }
}
