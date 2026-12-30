package com.eliteproperties.controller;

import com.eliteproperties.security.AuthPrincipal;
import com.eliteproperties.service.EnquiryService;
import com.eliteproperties.service.EnquiryService.Submission;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

/** Contact form and "contact the agent" enquiries. */
@RestController
@RequestMapping("/api/forms")
public class FormController {
    private final EnquiryService enquiries;

    public FormController(EnquiryService enquiries) {
        this.enquiries = enquiries;
    }

    @PostMapping("/submit")
    public Map<String, Object> submit(@RequestBody Map<String, Object> b) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String userId = auth != null && auth.getPrincipal() instanceof AuthPrincipal p ? p.userId() : null;
        enquiries.submit(new Submission(AppointmentController.str(b, "name"), AppointmentController.str(b, "email"),
                AppointmentController.str(b, "phone"), AppointmentController.str(b, "message"),
                AppointmentController.str(b, "propertyId")), userId);
        return Map.of("success", true, "message", "Thank you! Your message has been sent.");
    }

    /** A signed-in user's own enquiries, for the dashboard. */
    @GetMapping("/mine")
    public Map<String, Object> mine(@AuthenticationPrincipal AuthPrincipal user, @RequestParam(defaultValue = "1") int page,
                                    @RequestParam(defaultValue = "10") int limit) {
        return enquiries.list(null, null, user.userId(), page, limit);
    }
}
