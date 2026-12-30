package com.eliteproperties.controller;

import com.eliteproperties.exception.ApiException;
import com.eliteproperties.security.AuthPrincipal;
import com.eliteproperties.service.*;
import com.eliteproperties.service.ActivityLogService.Export;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Everything under /api/admin requires the ADMIN role (enforced in SecurityConfig). */
@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AdminService admin;
    private final PropertyService properties;
    private final AppointmentService appointments;
    private final EnquiryService enquiries;
    private final ActivityLogService activity;

    public AdminController(AdminService admin, PropertyService properties, AppointmentService appointments,
                           EnquiryService enquiries, ActivityLogService activity) {
        this.admin = admin;
        this.properties = properties;
        this.appointments = appointments;
        this.enquiries = enquiries;
        this.activity = activity;
    }

    @GetMapping("/session")
    public Map<String, Object> session(@AuthenticationPrincipal AuthPrincipal p) {
        return Map.of("success", true, "user", Map.of("id", p.userId(), "email", p.email(), "role", "admin"));
    }

    @GetMapping("/stats/overview")
    public Map<String, Object> overview() {
        return admin.overview();
    }

    // ------------------------------------------------------------ properties

    @GetMapping("/properties")
    public Map<String, Object> listProperties(@RequestParam Map<String, String> p) {
        return properties.listAdmin(ProductController.query(p, true), false);
    }

    @GetMapping("/properties/pending")
    public Map<String, Object> pending(@RequestParam Map<String, String> p) {
        return properties.listAdmin(ProductController.query(p, true), true);
    }

    @GetMapping("/properties/{id}")
    public Map<String, Object> property(@PathVariable String id) {
        return Map.of("success", true, "property", properties.getAdmin(id));
    }

    @PutMapping("/properties/{id}/approve")
    public Map<String, Object> approve(@PathVariable String id, @RequestBody(required = false) Map<String, Object> b) {
        Map<String, Object> body = b == null ? Map.of() : b;
        return Map.of("success", true, "message", "Listing approved", "property",
                properties.approve(id, AppointmentController.lng(body, "expectedVersion")));
    }

    @PutMapping("/properties/{id}/reject")
    public Map<String, Object> reject(@PathVariable String id, @RequestBody Map<String, Object> b) {
        return Map.of("success", true, "message", "Listing rejected", "property",
                properties.reject(id, AppointmentController.lng(b, "expectedVersion"), AppointmentController.str(b, "reason")));
    }

    @PostMapping("/properties/bulk-{action}")
    public Map<String, Object> bulkProperties(@PathVariable String action, @RequestBody Map<String, Object> b) {
        if (!List.of("approve", "reject", "delete").contains(action)) throw ApiException.notFound("Unknown action");
        return properties.bulk(action, ids(b, "propertyIds"), versions(b), AppointmentController.str(b, "reason"));
    }

    // ----------------------------------------------------------------- users

    @GetMapping("/users")
    public Map<String, Object> users(@RequestParam Map<String, String> p) {
        return admin.listUsers(new AdminService.UserQuery(p.get("search"), p.get("status"), p.get("sortBy"), p.get("sortOrder"),
                intOr(p.get("page"), 1), intOr(p.get("limit"), 20)));
    }

    @GetMapping("/users/{id}")
    public Map<String, Object> user(@PathVariable String id, @RequestParam(defaultValue = "1") int propertyPage,
                                    @RequestParam(defaultValue = "1") int appointmentPage) {
        return admin.userDetail(id, propertyPage, appointmentPage);
    }

    @PutMapping("/users/{id}/{action}")
    public Map<String, Object> moderate(@AuthenticationPrincipal AuthPrincipal actor, @PathVariable String id,
                                        @PathVariable String action, @RequestBody(required = false) Map<String, Object> b) {
        if (!List.of("suspend", "ban", "unban").contains(action)) throw ApiException.notFound("Unknown action");
        Map<String, Object> body = b == null ? Map.of() : b;
        Long days = AppointmentController.lng(body, "days");
        return Map.of("success", true, "user", admin.moderate(id, action, AppointmentController.lng(body, "expectedVersion"),
                AppointmentController.str(body, "reason"), days == null ? null : days.intValue(), actor));
    }

    @DeleteMapping("/users/{id}")
    public Map<String, Object> deleteUser(@AuthenticationPrincipal AuthPrincipal actor, @PathVariable String id,
                                          @RequestBody(required = false) Map<String, Object> b) {
        Map<String, Object> body = b == null ? Map.of() : b;
        return Map.of("success", true, "user", admin.moderate(id, "delete", AppointmentController.lng(body, "expectedVersion"), null, null, actor));
    }

    @PostMapping("/users/bulk-{action}")
    public Map<String, Object> bulkUsers(@AuthenticationPrincipal AuthPrincipal actor, @PathVariable String action,
                                         @RequestBody Map<String, Object> b) {
        if (!List.of("suspend", "ban").contains(action)) throw ApiException.notFound("Unknown action");
        Long days = AppointmentController.lng(b, "days");
        return admin.bulkModerate(action, ids(b, "userIds"), versions(b), AppointmentController.str(b, "reason"),
                days == null ? null : days.intValue(), actor);
    }

    // ---------------------------------------------------------- appointments

    @GetMapping("/appointments")
    public Map<String, Object> appointments(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int limit,
                                            @RequestParam(required = false) String status, @RequestParam(required = false) String search) {
        return appointments.list(null, status, search, page, limit);
    }

    @GetMapping("/appointments/{id}")
    public Map<String, Object> appointment(@PathVariable String id) {
        return Map.of("success", true, "appointment", appointments.get(id));
    }

    @PutMapping("/appointments/status")
    public Map<String, Object> appointmentStatus(@RequestBody Map<String, Object> b) {
        return Map.of("success", true, "appointment", appointments.setStatus(AppointmentController.str(b, "appointmentId"),
                AppointmentController.str(b, "status"), AppointmentController.str(b, "reason"), AppointmentController.lng(b, "expectedVersion")));
    }

    // ---------------------------------------------------- enquiries ("leads")

    @GetMapping("/leads")
    public Map<String, Object> leads(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int limit,
                                     @RequestParam(required = false) String status, @RequestParam(required = false) String search) {
        return enquiries.list(status, search, null, page, limit);
    }

    @GetMapping("/leads/{id}")
    public Map<String, Object> lead(@PathVariable String id) {
        return Map.of("success", true, "lead", enquiries.get(id));
    }

    @PutMapping("/leads/{id}")
    public Map<String, Object> updateLead(@PathVariable String id, @RequestBody Map<String, Object> b) {
        return Map.of("success", true, "lead", enquiries.update(id, AppointmentController.str(b, "status"),
                AppointmentController.str(b, "adminNote"), AppointmentController.lng(b, "expectedVersion")));
    }

    // ---------------------------------------------------------- activity logs

    private static ActivityLogService.Filter filter(Map<String, String> p) {
        return new ActivityLogService.Filter(p.get("action"), p.get("targetType"), p.get("targetId"), p.get("actorType"),
                p.get("actorEmail") != null ? p.get("actorEmail") : p.get("adminEmail"), p.get("search"), p.get("startDate"), p.get("endDate"));
    }

    @GetMapping("/activity-logs")
    public Map<String, Object> logs(@RequestParam Map<String, String> p) {
        int page = intOr(p.get("page"), 1);
        int limit = Math.min(intOr(p.get("limit"), 15), 100);
        if (page < 1 || limit < 1) throw ApiException.badRequest("Invalid page", "page");
        try {
            return activity.list(filter(p), page, limit);
        } catch (java.time.format.DateTimeParseException e) {
            throw ApiException.badRequest("Dates must look like 2025-01-31", "startDate");
        }
    }

    @GetMapping("/activity-logs/export")
    public ResponseEntity<byte[]> export(@RequestParam Map<String, String> p) {
        Export e;
        try {
            e = activity.export(filter(p));
        } catch (java.time.format.DateTimeParseException ex) {
            throw ApiException.badRequest("Dates must look like 2025-01-31", "startDate");
        }
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"activity-logs.csv\"")
                .header("X-Export-Limit", String.valueOf(ActivityLogService.EXPORT_LIMIT))
                .header("X-Export-Total", String.valueOf(e.total()))
                .header("X-Export-Truncated", String.valueOf(e.truncated()))
                .body(e.csv().getBytes(StandardCharsets.UTF_8));
    }

    // ---------------------------------------------------------------- helpers

    private static int intOr(String v, int fallback) {
        if (v == null || v.isBlank()) return fallback;
        try {
            return Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("Invalid number", "page");
        }
    }

    @SuppressWarnings("unchecked")
    private static List<String> ids(Map<String, Object> b, String key) {
        Object v = b.get(key);
        if (!(v instanceof List<?> l) || l.isEmpty() || l.size() > 100) throw ApiException.badRequest("Select 1 to 100 records", key);
        return ((List<Object>) l).stream().map(Object::toString).toList();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Long> versions(Map<String, Object> b) {
        Object v = b.get("expectedVersions");
        if (!(v instanceof Map<?, ?> m)) return Map.of();
        Map<String, Long> out = new java.util.HashMap<>();
        ((Map<Object, Object>) m).forEach((k, x) -> out.put(k.toString(), Long.valueOf(x.toString())));
        return out;
    }
}
