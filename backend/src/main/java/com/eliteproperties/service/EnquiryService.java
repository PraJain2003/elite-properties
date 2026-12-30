package com.eliteproperties.service;

import com.eliteproperties.dto.LeadDto;
import com.eliteproperties.dto.PageDto;
import com.eliteproperties.entity.Enquiry;
import com.eliteproperties.entity.Property;
import com.eliteproperties.entity.User;
import com.eliteproperties.exception.ApiException;
import com.eliteproperties.repository.EnquiryRepository;
import com.eliteproperties.repository.PropertyRepository;
import com.eliteproperties.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import java.util.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Contact messages and property enquiries (the admin panel calls them leads). */
@Service
public class EnquiryService {
    private static final Set<String> STATUSES = Set.of("new", "in_progress", "resolved");

    public record Submission(String name, String email, String phone, String message, String propertyId) {}

    private final EnquiryRepository enquiries;
    private final PropertyRepository properties;
    private final UserRepository users;
    private final ActivityLogService activity;

    public EnquiryService(EnquiryRepository enquiries, PropertyRepository properties, UserRepository users, ActivityLogService activity) {
        this.enquiries = enquiries;
        this.properties = properties;
        this.users = users;
        this.activity = activity;
    }

    @Transactional
    public LeadDto submit(Submission s, String userId) {
        if (!notBlank(s.name()) || s.name().length() > 120) throw ApiException.badRequest("Name is required", "name");
        if (!notBlank(s.email()) || !s.email().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) throw ApiException.badRequest("Valid email is required", "email");
        if (notBlank(s.phone()) && !s.phone().matches("^\\+?[\\d\\s()-]{7,30}$")) throw ApiException.badRequest("Invalid phone number", "phone");
        if (!notBlank(s.message()) || s.message().trim().length() < 5 || s.message().length() > 2000) {
            throw ApiException.badRequest("Message must be 5 to 2000 characters", "message");
        }
        Enquiry e = new Enquiry();
        e.setName(s.name().trim());
        e.setEmail(s.email().trim().toLowerCase());
        e.setPhone(notBlank(s.phone()) ? s.phone().trim() : null);
        e.setMessage(s.message().trim());
        if (notBlank(s.propertyId())) {
            Property p = properties.findById(s.propertyId()).orElseThrow(() -> ApiException.notFound("Property not found"));
            e.setProperty(p);
        }
        if (userId != null) e.setUser(users.findById(userId).orElse(null));
        enquiries.save(e);
        activity.record("ENQUIRY_SUBMITTED", "lead", e.getId(), e.getProperty() == null ? "contact form" : e.getProperty().getTitle());
        return LeadDto.of(e);
    }

    private Specification<Enquiry> spec(String status, String search, String userId) {
        return (r, q, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (notBlank(status) && !"all".equalsIgnoreCase(status)) p.add(cb.equal(r.get("status"), status));
            if (userId != null) p.add(cb.equal(r.get("user").get("id"), userId));
            if (notBlank(search)) {
                String l = "%" + search.trim().toLowerCase() + "%";
                p.add(cb.or(cb.like(cb.lower(r.get("name")), l), cb.like(cb.lower(r.get("email")), l), cb.like(cb.lower(r.get("message")), l)));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
    }

    @Transactional(readOnly = true)
    public Map<String, Object> list(String status, String search, String userId, int page, int limit) {
        if (page < 1 || limit < 1 || limit > 100) throw ApiException.badRequest("Invalid page", "page");
        if (notBlank(status) && !"all".equals(status) && !STATUSES.contains(status)) throw ApiException.badRequest("Invalid status", "status");
        Page<Enquiry> result = enquiries.findAll(spec(status, search, userId), PageRequest.of(page - 1, limit, Sort.by(Sort.Direction.DESC, "createdAt")));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("leads", result.map(LeadDto::of).getContent());
        body.put("pagination", PageDto.of(result, page, limit, null));
        return body;
    }

    @Transactional(readOnly = true)
    public LeadDto get(String id) {
        return LeadDto.of(enquiries.findById(id).orElseThrow(() -> ApiException.notFound("Inquiry not found")));
    }

    @Transactional
    public LeadDto update(String id, String status, String adminNote, Long expectedVersion) {
        Enquiry e = enquiries.findById(id).orElseThrow(() -> ApiException.notFound("Inquiry not found"));
        if (expectedVersion != null && expectedVersion != e.getVersion()) throw ApiException.conflict("This inquiry was changed. Refresh and try again.");
        if (notBlank(status)) {
            if (!STATUSES.contains(status)) throw ApiException.badRequest("Invalid status", "status");
            e.setStatus(status);
        }
        if (adminNote != null) e.setAdminNote(adminNote.substring(0, Math.min(adminNote.length(), 1000)));
        enquiries.saveAndFlush(e);
        activity.record("ENQUIRY_UPDATED", "lead", id, status);
        return LeadDto.of(e);
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
