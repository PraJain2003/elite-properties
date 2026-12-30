package com.eliteproperties.dto;

import com.eliteproperties.entity.Property;
import com.eliteproperties.entity.PropertyImage;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PropertyDto(
        @JsonProperty("_id") String id,
        String title,
        String location,
        long price,
        int beds,
        int baths,
        int sqft,
        String type,
        String purpose,
        String availability,
        String marketStatus,
        String description,
        String phone,
        List<String> image,
        List<String> amenities,
        String googleMapLink,
        String status,
        long version,
        Instant expiresAt,
        Instant createdAt,
        Instant updatedAt,
        OwnerDto owner,
        String ownerId,
        String rejectionReason,
        Instant archivedAt) {

    public record OwnerDto(@JsonProperty("_id") String id, String name, String email) {}

    public static PropertyDto of(Property p, String publicUrl, boolean admin) {
        List<String> images = p.getImages().stream().map(i -> imageUrl(i, publicUrl)).toList();
        String status = p.getStatus();
        if ("active".equals(status) && p.getExpiresAt() != null && !p.getExpiresAt().isAfter(Instant.now())) {
            status = "expired";
        }
        OwnerDto owner = null;
        if (admin && p.getOwner() != null) {
            owner = new OwnerDto(p.getOwner().getId(), p.getOwner().getName(), p.getOwner().getEmail());
        }
        return new PropertyDto(p.getId(), p.getTitle(), p.getLocation(), p.getPrice(), p.getBeds(), p.getBaths(),
                p.getSqft(), p.getType(), p.getPurpose(), p.getPurpose(), p.getMarketStatus(),
                p.getDescription(), p.getPhone(), images, List.copyOf(p.getAmenities()), p.getGoogleMapLink(),
                status, p.getVersion(), p.getExpiresAt(), p.getCreatedAt(), p.getUpdatedAt(), owner,
                admin && p.getOwner() != null ? p.getOwner().getId() : null,
                admin ? p.getRejectionReason() : null, admin ? p.getArchivedAt() : null);
    }

    public static String imageUrl(PropertyImage i, String publicUrl) {
        return i.getUrl() != null ? i.getUrl() : publicUrl + "/api/images/" + i.getId();
    }
}
