package com.eliteproperties.dto;

import com.eliteproperties.entity.Enquiry;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record LeadDto(
        @JsonProperty("_id") String id,
        String name,
        String email,
        String phone,
        String message,
        String status,
        String adminNote,
        String propertyId,
        String propertyTitle,
        long version,
        Instant createdAt,
        Instant updatedAt) {

    public static LeadDto of(Enquiry e) {
        return new LeadDto(e.getId(), e.getName(), e.getEmail(), e.getPhone(), e.getMessage(), e.getStatus(),
                e.getAdminNote(), e.getProperty() == null ? null : e.getProperty().getId(),
                e.getProperty() == null ? null : e.getProperty().getTitle(),
                e.getVersion(), e.getCreatedAt(), e.getUpdatedAt());
    }
}
