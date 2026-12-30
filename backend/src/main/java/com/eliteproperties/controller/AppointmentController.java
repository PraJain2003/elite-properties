package com.eliteproperties.controller;

import com.eliteproperties.exception.ApiException;
import com.eliteproperties.security.AuthPrincipal;
import com.eliteproperties.service.AppointmentService;
import com.eliteproperties.service.AppointmentService.Booking;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

/** Visit requests: guests or signed-in users create them, users cancel their own, admins manage all. */
@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {
    private final AppointmentService appointments;

    public AppointmentController(AppointmentService appointments) {
        this.appointments = appointments;
    }

    private static Booking booking(Map<String, Object> b) {
        return new Booking(str(b, "propertyId"), str(b, "date"), str(b, "time"), str(b, "name"), str(b, "email"),
                str(b, "phone"), b.get("notes") != null ? str(b, "notes") : str(b, "message"));
    }

    static String str(Map<String, Object> m, String k) {
        Object v = m.get(k);
        return v == null ? null : v.toString();
    }

    static Long lng(Map<String, Object> m, String k) {
        Object v = m.get(k);
        if (v == null) return null;
        try {
            return Long.valueOf(v.toString());
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("Invalid " + k, k);
        }
    }

    /** Works for guests and signed-in users: a valid token links the request to the account. */
    @PostMapping({"/schedule", "/schedule/auth"})
    public Map<String, Object> schedule(@RequestBody Map<String, Object> body) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String userId = auth != null && auth.getPrincipal() instanceof AuthPrincipal p ? p.userId() : null;
        return Map.of("success", true, "message", "Viewing requested. We will confirm shortly.",
                "appointment", appointments.schedule(booking(body), userId));
    }

    @GetMapping("/user")
    public Map<String, Object> mine(@AuthenticationPrincipal AuthPrincipal user, @RequestParam(defaultValue = "1") int page,
                                    @RequestParam(defaultValue = "10") int limit, @RequestParam(required = false) String status) {
        return appointments.list(user.userId(), status, null, page, limit);
    }

    @GetMapping("/upcoming")
    public Map<String, Object> upcoming(@AuthenticationPrincipal AuthPrincipal user) {
        return appointments.list(user.userId(), "confirmed", null, 1, 10);
    }

    @PutMapping("/cancel/{id}")
    public Map<String, Object> cancel(@AuthenticationPrincipal AuthPrincipal user, @PathVariable String id,
                                      @RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> b = body == null ? Map.of() : body;
        return Map.of("success", true, "message", "Appointment cancelled",
                "appointment", appointments.cancelOwn(id, user.userId(), str(b, "reason"), lng(b, "expectedVersion")));
    }

    @PutMapping("/feedback/{id}")
    public Map<String, Object> feedback(@AuthenticationPrincipal AuthPrincipal user, @PathVariable String id,
                                        @RequestBody Map<String, Object> body) {
        int rating = body.get("rating") == null ? 0 : Integer.parseInt(body.get("rating").toString());
        return Map.of("success", true, "appointment", appointments.feedback(id, user.userId(), rating, str(body, "comment")));
    }

    // ---- admin (also reachable through /api/admin/appointments) ----

    @GetMapping("/all")
    public Map<String, Object> all(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int limit,
                                   @RequestParam(required = false) String status, @RequestParam(required = false) String search) {
        return appointments.list(null, status, search, page, limit);
    }

    @PutMapping("/status")
    public Map<String, Object> status(@RequestBody Map<String, Object> body) {
        return Map.of("success", true, "appointment", appointments.setStatus(str(body, "appointmentId"), str(body, "status"),
                str(body, "reason"), lng(body, "expectedVersion")));
    }

    @PutMapping("/update-meeting")
    public Map<String, Object> meeting(@RequestBody Map<String, Object> body) {
        return Map.of("success", true, "appointment", appointments.setMeetingLink(str(body, "appointmentId"),
                str(body, "meetingLink"), lng(body, "expectedVersion")));
    }
}
