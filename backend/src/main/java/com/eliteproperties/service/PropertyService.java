package com.eliteproperties.service;

import com.eliteproperties.dto.PageDto;
import com.eliteproperties.dto.PropertyDto;
import com.eliteproperties.entity.ImageBlob;
import com.eliteproperties.entity.Property;
import com.eliteproperties.entity.PropertyImage;
import com.eliteproperties.entity.User;
import com.eliteproperties.exception.ApiException;
import com.eliteproperties.repository.PropertyImageRepository;
import com.eliteproperties.repository.PropertyRepository;
import com.eliteproperties.repository.UserRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import java.io.IOException;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class PropertyService {
    public static final List<String> TYPES = List.of("Flat", "House", "Villa", "Plot", "Penthouse", "Studio", "Commercial");
    private static final Set<String> STATUSES = Set.of("pending", "active", "rejected", "expired", "archived");
    private static final Set<String> MARKET = Set.of("available", "sold", "rented");
    private static final int MAX_IMAGES = 4;
    private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;

    private final PropertyRepository properties;
    private final PropertyImageRepository images;
    private final UserRepository users;
    private final ActivityLogService activity;
    private final ObjectMapper mapper;
    private final String publicUrl;

    public PropertyService(PropertyRepository properties, PropertyImageRepository images, UserRepository users,
                           ActivityLogService activity, ObjectMapper mapper, @Value("${app.public-url}") String publicUrl) {
        this.properties = properties;
        this.images = images;
        this.users = users;
        this.activity = activity;
        this.mapper = mapper;
        this.publicUrl = publicUrl.replaceAll("/+$", "");
    }

    // ---------------------------------------------------------------- search

    /** Query-string filters accepted by the public and admin listing endpoints. */
    public record Query(String search, String location, String type, String availability, Long minPrice, Long maxPrice,
                        Integer bedrooms, Integer bathrooms, String amenities, String status, String sort,
                        String ownerId, int page, int limit) {}

    private static Specification<Property> visibleToPublic() {
        return (r, q, cb) -> cb.and(cb.equal(r.get("status"), "active"), cb.isNull(r.get("archivedAt")),
                cb.or(cb.isNull(r.get("expiresAt")), cb.greaterThan(r.get("expiresAt"), Instant.now())));
    }

    private static String like(String s) {
        return "%" + s.trim().toLowerCase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }

    private Specification<Property> filters(Query q) {
        return (r, cq, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (notBlank(q.search())) {
                String l = like(q.search());
                p.add(cb.or(cb.like(cb.lower(r.get("title")), l, '\\'), cb.like(cb.lower(r.get("location")), l, '\\'),
                        cb.like(cb.lower(r.get("type")), l, '\\')));
            }
            if (notBlank(q.location())) p.add(cb.like(cb.lower(r.get("location")), like(q.location()), '\\'));
            if (notBlank(q.type()) && !"all".equalsIgnoreCase(q.type())) {
                List<String> wanted = new ArrayList<>();
                for (String t : q.type().split(",")) {
                    String n = t.trim().toLowerCase();
                    if (n.isEmpty()) continue;
                    wanted.add(n);
                    if (n.equals("apartment")) wanted.add("flat");
                    if (n.equals("office")) wanted.add("commercial");
                }
                if (!wanted.isEmpty()) p.add(cb.lower(r.get("type")).in(wanted));
            }
            if (notBlank(q.availability()) && !"all".equalsIgnoreCase(q.availability())) {
                p.add(cb.equal(r.get("purpose"), purpose(q.availability())));
            }
            if (q.minPrice() != null) p.add(cb.greaterThanOrEqualTo(r.get("price"), q.minPrice()));
            if (q.maxPrice() != null) p.add(cb.lessThanOrEqualTo(r.get("price"), q.maxPrice()));
            if (q.bedrooms() != null) p.add(cb.greaterThanOrEqualTo(r.get("beds"), q.bedrooms()));
            if (q.bathrooms() != null) p.add(cb.greaterThanOrEqualTo(r.get("baths"), q.bathrooms()));
            if (notBlank(q.amenities())) {
                for (String a : q.amenities().split(",")) {
                    if (a.isBlank()) continue;
                    var sub = cq.subquery(Long.class);
                    var ar = sub.from(Property.class);
                    jakarta.persistence.criteria.Join<Property, String> am = ar.join("amenities");
                    sub.select(cb.literal(1L)).where(cb.equal(ar.get("id"), r.get("id")), cb.equal(cb.lower(am), a.trim().toLowerCase()));
                    p.add(cb.exists(sub));
                }
            }
            if (notBlank(q.ownerId())) p.add(cb.equal(r.join("owner", JoinType.LEFT).get("id"), q.ownerId()));
            return cb.and(p.toArray(new Predicate[0]));
        };
    }

    private static Sort sort(String s) {
        Sort tie = Sort.by(Sort.Direction.DESC, "id");
        return switch (s == null ? "newest" : s) {
            case "price-low" -> Sort.by(Sort.Direction.ASC, "price").and(tie);
            case "price-high" -> Sort.by(Sort.Direction.DESC, "price").and(tie);
            case "beds" -> Sort.by(Sort.Direction.DESC, "beds").and(tie);
            case "featured", "newest" -> Sort.by(Sort.Direction.DESC, "createdAt").and(tie);
            default -> throw ApiException.badRequest("Invalid sort", "sort");
        };
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> listPublic(Query q) {
        validateQuery(q);
        Page<Property> page = properties.findAll(visibleToPublic().and(filters(q)),
                PageRequest.of(q.page() - 1, q.limit(), sort(q.sort())));
        return listBody(page, q, false);
    }

    /** Admin catalog: any status, optionally filtered. */
    @Transactional(readOnly = true)
    public Map<String, Object> listAdmin(Query q, boolean pendingOnly) {
        validateQuery(q);
        String status = pendingOnly ? "pending" : q.status();
        Specification<Property> spec = filters(q);
        if (notBlank(status) && !"all".equalsIgnoreCase(status)) {
            if (!STATUSES.contains(status)) throw ApiException.badRequest("Invalid status", "status");
            spec = spec.and(statusSpec(status));
        }
        Page<Property> page = properties.findAll(spec, PageRequest.of(q.page() - 1, q.limit(), sort(q.sort())));
        Map<String, Object> body = listBody(page, q, true);
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String s : STATUSES) counts.put(s, properties.count(statusSpec(s)));
        body.put("statusCounts", counts);
        return body;
    }

    private static Specification<Property> statusSpec(String s) {
        return (r, q, cb) -> {
            Instant now = Instant.now();
            Predicate expired = cb.and(cb.equal(r.get("status"), "active"), cb.isNotNull(r.get("expiresAt")), cb.lessThanOrEqualTo(r.get("expiresAt"), now));
            if (s.equals("expired")) return cb.or(cb.equal(r.get("status"), "expired"), expired);
            if (s.equals("active")) return cb.and(cb.equal(r.get("status"), "active"), cb.not(expired));
            return cb.equal(r.get("status"), s);
        };
    }

    private void validateQuery(Query q) {
        if (q.page() < 1) throw ApiException.badRequest("Invalid page", "page");
        if (q.limit() < 1 || q.limit() > 100) throw ApiException.badRequest("Invalid limit", "limit");
        if (q.minPrice() != null && q.maxPrice() != null && q.minPrice() > q.maxPrice()) {
            throw ApiException.badRequest("Invalid price range", "minPrice");
        }
        if (notBlank(q.availability()) && !"all".equalsIgnoreCase(q.availability())) purpose(q.availability());
    }

    private Map<String, Object> listBody(Page<Property> page, Query q, boolean admin) {
        List<PropertyDto> dtos = page.getContent().stream().map(p -> PropertyDto.of(p, publicUrl, admin)).toList();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("success", true);
        body.put("property", dtos);
        body.put("properties", dtos);
        body.put("pagination", PageDto.of(page, q.page(), q.limit(), "totalProperties"));
        return body;
    }

    @Transactional(readOnly = true)
    public PropertyDto getPublic(String id) {
        Property p = properties.findOne(visibleToPublic().and((r, q, cb) -> cb.equal(r.get("id"), id)))
                .orElseThrow(() -> ApiException.notFound("Property not found"));
        return PropertyDto.of(p, publicUrl, false);
    }

    @Transactional(readOnly = true)
    public PropertyDto getAdmin(String id) {
        return PropertyDto.of(properties.findWithOwnerById(id).orElseThrow(() -> ApiException.notFound("Property not found")), publicUrl, true);
    }

    @Transactional(readOnly = true)
    public PropertyDto getOwned(String id, String userId) {
        return PropertyDto.of(owned(id, userId), publicUrl, false);
    }

    private Property owned(String id, String userId) {
        Property p = properties.findWithOwnerById(id).orElseThrow(() -> ApiException.notFound("Property not found"));
        if (p.getOwner() == null || !p.getOwner().getId().equals(userId)) throw ApiException.notFound("Property not found");
        return p;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> listOwned(String userId, int page, int limit) {
        if (page < 1 || limit < 1 || limit > 100) throw ApiException.badRequest("Invalid page", "page");
        Page<Property> result = properties.findAll((r, q, cb) -> cb.and(cb.equal(r.get("owner").get("id"), userId),
                cb.notEqual(r.get("status"), "archived")), PageRequest.of(page - 1, limit, sort("newest")));
        Query q = new Query(null, null, null, null, null, null, null, null, null, null, null, userId, page, limit);
        return listBody(result, q, false);
    }

    // ------------------------------------------------------------ create/edit

    /** Form fields shared by the admin (multipart) and member (multipart) endpoints. */
    private record Input(String title, String location, long price, int beds, int baths, int sqft, String type,
                         String purpose, String marketStatus, String description, String phone, String googleMapLink,
                         List<String> amenities) {}

    private Input parse(Map<String, String> f, Property existing) {
        String purposeRaw = f.getOrDefault("purpose", f.get("availability"));
        String type = f.getOrDefault("type", existing == null ? null : existing.getType());
        String title = f.getOrDefault("title", existing == null ? null : existing.getTitle());
        String location = f.getOrDefault("location", existing == null ? null : existing.getLocation());
        if (!notBlank(title) || title.trim().length() > 200) throw ApiException.badRequest("Title is required (max 200 characters)", "title");
        if (!notBlank(location) || location.trim().length() > 300) throw ApiException.badRequest("Location is required (max 300 characters)", "location");
        String normalizedType = TYPES.stream().filter(t -> t.equalsIgnoreCase(type == null ? "" : type.trim()))
                .findFirst().orElseGet(() -> "apartment".equalsIgnoreCase(type) ? "Flat" : null);
        if (normalizedType == null) throw ApiException.badRequest("Type must be one of " + String.join(", ", TYPES), "type");
        String purpose = notBlank(purposeRaw) ? purpose(purposeRaw) : existing != null ? existing.getPurpose() : null;
        if (purpose == null) throw ApiException.badRequest("Choose Buy or Rent", "purpose");
        String market = f.getOrDefault("marketStatus", existing == null ? "available" : existing.getMarketStatus());
        if (!MARKET.contains(market)) throw ApiException.badRequest("Invalid market status", "marketStatus");
        if ((market.equals("sold") && !purpose.equals("sale")) || (market.equals("rented") && !purpose.equals("rent"))) {
            throw ApiException.badRequest("Market status must match the listing purpose", "marketStatus");
        }
        String description = f.getOrDefault("description", existing == null ? "" : existing.getDescription());
        if (description.length() > 4000) throw ApiException.badRequest("Description is too long (max 4000)", "description");
        String phone = f.getOrDefault("phone", existing == null ? "" : existing.getPhone());
        if (!phone.isEmpty() && !phone.matches("^\\+?[\\d\\s()-]{7,30}$")) throw ApiException.badRequest("Invalid phone number", "phone");
        String map = f.getOrDefault("googleMapLink", existing == null ? "" : existing.getGoogleMapLink());
        if (!map.isEmpty() && !map.matches("^https://(www\\.)?(google\\.[a-z.]+/maps|maps\\.google\\.[a-z.]+|goo\\.gl/maps|maps\\.app\\.goo\\.gl)[^\\s]*$")) {
            throw ApiException.badRequest("Map link must be a Google Maps https link", "googleMapLink");
        }
        List<String> amenities = f.containsKey("amenities") ? jsonList(f.get("amenities"), "amenities")
                : existing == null ? List.of() : List.copyOf(existing.getAmenities());
        if (amenities.size() > 30) throw ApiException.badRequest("Too many amenities (max 30)", "amenities");
        return new Input(title.trim(), location.trim(), longOf(f, "price", existing == null ? null : (long) existing.getPrice(), 1_000_000_000_000L),
                (int) longOf(f, "beds", existing == null ? null : (long) existing.getBeds(), 100),
                (int) longOf(f, "baths", existing == null ? null : (long) existing.getBaths(), 100),
                (int) longOf(f, "sqft", existing == null ? null : (long) existing.getSqft(), 10_000_000),
                normalizedType, purpose, market, description.trim(), phone.trim(), map.trim(),
                amenities.stream().map(String::trim).filter(s -> !s.isEmpty() && s.length() <= 100).distinct().toList());
    }

    private static long longOf(Map<String, String> f, String key, Long fallback, long max) {
        String v = f.get(key);
        if (v == null || v.isBlank()) {
            if (fallback != null) return fallback;
            throw ApiException.badRequest("Invalid " + key, key);
        }
        try {
            long n = (long) Double.parseDouble(v.trim());
            if (n < 0 || n > max) throw new NumberFormatException();
            return n;
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("Invalid " + key, key);
        }
    }

    private List<String> jsonList(String raw, String field) {
        try {
            String t = raw.trim();
            if (t.startsWith("[")) return mapper.readValue(t, new TypeReference<List<String>>() {});
            return Arrays.stream(t.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        } catch (IOException e) {
            throw ApiException.badRequest("Invalid " + field, field);
        }
    }

    private void apply(Property p, Input in) {
        p.setTitle(in.title());
        p.setLocation(in.location());
        p.setPrice(in.price());
        p.setBeds(in.beds());
        p.setBaths(in.baths());
        p.setSqft(in.sqft());
        p.setType(in.type());
        p.setPurpose(in.purpose());
        p.setMarketStatus(in.marketStatus());
        p.setDescription(in.description());
        p.setPhone(in.phone());
        p.setGoogleMapLink(in.googleMapLink());
        p.getAmenities().clear();
        p.getAmenities().addAll(in.amenities());
    }

    /**
     * Creates a listing. Admin listings go live immediately; member submissions wait for approval.
     */
    @Transactional
    public PropertyDto create(Map<String, String> fields, List<MultipartFile> files, String actorId, boolean admin) {
        Input in = parse(fields, null);
        Property p = new Property();
        apply(p, in);
        User owner = users.findById(actorId).orElseThrow(() -> ApiException.unauthorized("Please sign in again"));
        p.setOwner(owner);
        p.setStatus(admin ? "active" : "pending");
        addImages(p, files);
        properties.saveAndFlush(p);
        activity.record(admin ? "PROPERTY_CREATED" : "PROPERTY_SUBMITTED", "property", p.getId(), p.getTitle());
        return PropertyDto.of(p, publicUrl, admin);
    }

    @Transactional
    public PropertyDto update(String id, Map<String, String> fields, List<MultipartFile> files, String actorId, boolean admin) {
        Property p = admin ? properties.findWithOwnerById(id).orElseThrow(() -> ApiException.notFound("Property not found")) : owned(id, actorId);
        checkVersion(p, fields.get("expectedVersion"));
        if (!admin && "archived".equals(p.getStatus())) throw ApiException.notFound("Property not found");
        apply(p, parse(fields, p));
        if (fields.containsKey("retainedImages")) {
            Set<String> keep = new HashSet<>(jsonList(fields.get("retainedImages"), "retainedImages"));
            p.getImages().removeIf(i -> !keep.contains(PropertyDto.imageUrl(i, publicUrl)));
        }
        addImages(p, files);
        if (!admin) {
            p.setStatus("pending"); // edits by the owner are reviewed again
            p.setRejectionReason(null);
        }
        properties.saveAndFlush(p);
        activity.record("PROPERTY_UPDATED", "property", p.getId(), p.getTitle());
        return PropertyDto.of(p, publicUrl, admin);
    }

    private void checkVersion(Property p, String expected) {
        if (notBlank(expected) && Long.parseLong(expected.trim()) != p.getVersion()) {
            throw ApiException.conflict("This listing was changed by someone else. Refresh and try again.");
        }
    }

    private void addImages(Property p, List<MultipartFile> files) {
        List<MultipartFile> real = files == null ? List.of() : files.stream().filter(f -> f != null && !f.isEmpty()).toList();
        if (p.getImages().size() + real.size() > MAX_IMAGES) {
            throw ApiException.badRequest("A listing can have at most " + MAX_IMAGES + " photos", "images");
        }
        int position = p.getImages().stream().mapToInt(PropertyImage::getPosition).max().orElse(-1) + 1;
        for (MultipartFile f : real) {
            byte[] bytes;
            try {
                bytes = f.getBytes();
            } catch (IOException e) {
                throw ApiException.badRequest("Could not read the uploaded photo", "images");
            }
            String type = sniff(bytes);
            if (bytes.length > MAX_IMAGE_BYTES) throw ApiException.badRequest("Each photo must be 5 MB or smaller", "images");
            if (type == null) throw ApiException.badRequest("Photos must be JPEG, PNG or WebP images", "images");
            PropertyImage img = new PropertyImage();
            img.setProperty(p);
            ImageBlob blob = new ImageBlob();
            blob.setData(bytes);
            img.setBlob(blob);
            img.setContentType(type);
            img.setPosition(position++);
            p.getImages().add(img);
        }
    }

    /** Decides the type from the file's first bytes, never from the client-supplied name or header. */
    static String sniff(byte[] b) {
        if (b.length > 12 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) return "image/jpeg";
        if (b.length > 12 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return "image/png";
        if (b.length > 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') return "image/webp";
        return null;
    }

    // ------------------------------------------------------------- lifecycle

    @Transactional
    public PropertyDto archive(String id, String expectedVersion) {
        Property p = properties.findWithOwnerById(id).orElseThrow(() -> ApiException.notFound("Property not found"));
        checkVersion(p, expectedVersion);
        p.setStatus("archived");
        p.setArchivedAt(Instant.now());
        properties.saveAndFlush(p);
        activity.record("PROPERTY_ARCHIVED", "property", id, p.getTitle());
        return PropertyDto.of(p, publicUrl, true);
    }

    @Transactional
    public void archiveOwned(String id, String userId, String expectedVersion) {
        Property p = owned(id, userId);
        checkVersion(p, expectedVersion);
        p.setStatus("archived");
        p.setArchivedAt(Instant.now());
        activity.record("PROPERTY_ARCHIVED", "property", id, p.getTitle());
    }

    @Transactional
    public PropertyDto approve(String id, Long expectedVersion) {
        Property p = properties.findWithOwnerById(id).orElseThrow(() -> ApiException.notFound("Property not found"));
        checkVersion(p, expectedVersion == null ? null : String.valueOf(expectedVersion));
        p.setStatus("active");
        p.setRejectionReason(null);
        p.setArchivedAt(null);
        properties.saveAndFlush(p);
        activity.record("PROPERTY_APPROVED", "property", id, p.getTitle());
        return PropertyDto.of(p, publicUrl, true);
    }

    @Transactional
    public PropertyDto reject(String id, Long expectedVersion, String reason) {
        if (!notBlank(reason)) throw ApiException.badRequest("A reason is required", "reason");
        Property p = properties.findWithOwnerById(id).orElseThrow(() -> ApiException.notFound("Property not found"));
        checkVersion(p, expectedVersion == null ? null : String.valueOf(expectedVersion));
        p.setStatus("rejected");
        p.setRejectionReason(reason.trim().substring(0, Math.min(reason.trim().length(), 500)));
        properties.saveAndFlush(p);
        activity.record("PROPERTY_REJECTED", "property", id, reason);
        return PropertyDto.of(p, publicUrl, true);
    }

    /** Applies one action to many listings, reporting which ones failed. */
    @Transactional
    public Map<String, Object> bulk(String action, List<String> ids, Map<String, Long> versions, String reason) {
        int ok = 0;
        List<String> failed = new ArrayList<>();
        for (String id : ids) {
            try {
                Long v = versions == null ? null : versions.get(id);
                switch (action) {
                    case "approve" -> approve(id, v);
                    case "reject" -> reject(id, v, reason);
                    default -> archive(id, v == null ? null : String.valueOf(v));
                }
                ok++;
            } catch (ApiException e) {
                failed.add(id);
            }
        }
        return Map.of("success", true, "modified", ok, "failed", failed, "message", ok + " listing(s) updated");
    }

    // ------------------------------------------------------------- helpers

    @Transactional(readOnly = true)
    public PropertyImage image(String id) {
        PropertyImage img = images.findById(id).orElseThrow(() -> ApiException.notFound("Image not found"));
        if (img.getBlob() == null) throw ApiException.notFound("Image not found");
        img.getBlob().getData();
        return img;
    }

    public static String purpose(String raw) {
        String s = raw.trim().toLowerCase();
        if (s.equals("buy") || s.equals("sale") || s.equals("for sale")) return "sale";
        if (s.equals("rent") || s.equals("for rent")) return "rent";
        throw ApiException.badRequest("Choose Buy or Rent", "purpose");
    }

    public String publicUrl() {
        return publicUrl;
    }
}
