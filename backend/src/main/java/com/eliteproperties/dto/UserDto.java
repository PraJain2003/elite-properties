package com.eliteproperties.dto;

import com.eliteproperties.entity.User;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record UserDto(
        @JsonProperty("_id") String id,
        String name,
        String email,
        String role,
        String status,
        long version,
        @JsonProperty("isEmailVerified") boolean emailVerified,
        Instant createdAt,
        Instant updatedAt,
        Instant suspendedUntil,
        Long propertyCount,
        Long appointmentCount) {

    public static UserDto of(User u) {
        return of(u, null, null);
    }

    public static UserDto of(User u, Long properties, Long appointments) {
        return new UserDto(u.getId(), u.getName(), u.getEmail(), u.getRole().name().toLowerCase(), u.getStatus(),
                u.getVersion(), u.isEmailVerified(), u.getCreatedAt(), u.getUpdatedAt(), u.getSuspendedUntil(),
                properties, appointments);
    }
}
