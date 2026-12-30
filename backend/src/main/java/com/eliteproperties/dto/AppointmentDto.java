package com.eliteproperties.dto;

import com.eliteproperties.entity.Appointment;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AppointmentDto(
        @JsonProperty("_id") String id,
        Map<String, Object> propertyId,
        Map<String, Object> userId,
        Map<String, Object> guestInfo,
        String date,
        String time,
        Instant startsAt,
        Instant endsAt,
        String timeZone,
        String status,
        String meetingLink,
        String notes,
        String cancelReason,
        Map<String, Object> feedback,
        long version,
        Instant createdAt,
        Instant updatedAt) {

    public static AppointmentDto of(Appointment a, String publicUrl) {
        var p = a.getProperty();
        List<String> images = p.getImages().stream().map(i -> PropertyDto.imageUrl(i, publicUrl)).toList();
        Map<String, Object> property = Map.of("_id", p.getId(), "title", p.getTitle(),
                "location", p.getLocation(), "image", images);
        Map<String, Object> user = a.getUser() == null ? null
                : Map.of("_id", a.getUser().getId(), "name", a.getUser().getName(), "email", a.getUser().getEmail());
        Map<String, Object> guest = Map.of("name", a.getGuestName(), "email", a.getGuestEmail(), "phone", a.getGuestPhone());
        Map<String, Object> feedback = a.getFeedbackRating() == null ? null
                : Map.of("rating", a.getFeedbackRating(), "comment", a.getFeedbackComment() == null ? "" : a.getFeedbackComment());
        return new AppointmentDto(a.getId(), property, user, guest, a.getDate().toString(), a.getTime(),
                a.getStartsAt(), a.getEndsAt(), "Asia/Kolkata", a.getStatus(),
                a.getMeetingLink() == null ? "" : a.getMeetingLink(), a.getNotes(), a.getCancelReason(),
                feedback, a.getVersion(), a.getCreatedAt(), a.getUpdatedAt());
    }
}
