package com.eliteproperties.dto;

import com.eliteproperties.entity.ActivityLog;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record LogDto(
        @JsonProperty("_id") String id,
        String action,
        String actorType,
        String actorId,
        String actorEmail,
        String targetType,
        String targetId,
        String targetName,
        String metadata,
        String ipAddress,
        Instant createdAt) {

    public static LogDto of(ActivityLog l) {
        return new LogDto(l.getId(), l.getAction(), l.getActorType(), l.getActorId(), l.getActorEmail(),
                l.getTargetType(), l.getTargetId(), l.getDetails(), l.getDetails(), l.getIpAddress(), l.getCreatedAt());
    }
}
