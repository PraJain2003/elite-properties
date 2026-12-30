package com.eliteproperties.config;

import com.eliteproperties.entity.*;
import com.eliteproperties.repository.PropertyRepository;
import com.eliteproperties.repository.UserRepository;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * On start-up: makes sure the admin account from ADMIN_EMAIL / ADMIN_PASSWORD exists, and, when SEED_DEMO_DATA=true
 * and the catalog is empty, adds a demo user and sample listings. Existing data is never overwritten.
 */
@Component
public class DataInitializer implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository users;
    private final PropertyRepository properties;
    private final PasswordEncoder encoder;
    private final String adminEmail;
    private final String adminPassword;
    private final boolean seedDemo;
    private final String websiteUrl;

    public DataInitializer(UserRepository users, PropertyRepository properties, PasswordEncoder encoder,
                           @Value("${app.admin.email}") String adminEmail, @Value("${app.admin.password}") String adminPassword,
                           @Value("${app.seed-demo-data}") boolean seedDemo, @Value("${app.website-url}") String websiteUrl) {
        this.users = users;
        this.properties = properties;
        this.encoder = encoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.seedDemo = seedDemo;
        this.websiteUrl = websiteUrl.replaceAll("/+$", "");
    }

    private record Demo(int photo, String title, String location, long price, int beds, int baths, int sqft,
                        String type, String purpose, List<String> amenities) {}

    private static final List<Demo> LISTINGS = List.of(
            new Demo(1, "Coastal Retreat, 3BHK Sea-Facing Flat", "Marine Drive, Mumbai, Maharashtra", 42_500_000, 3, 3, 1900, "Flat", "sale", List.of("Sea view", "Parking", "Gym")),
            new Demo(2, "Desert Oasis, 4BHK Villa", "Vastrapur, Ahmedabad, Gujarat", 27_500_000, 4, 4, 3200, "Villa", "sale", List.of("Garden", "Parking", "Security")),
            new Demo(3, "The Glass Pavilion, 5BHK House", "Whitefield, Bangalore, Karnataka", 61_000_000, 5, 5, 4800, "House", "sale", List.of("Pool", "Garden", "Home office")),
            new Demo(4, "Skyline Penthouse with City Views", "Banjara Hills, Hyderabad, Telangana", 185_000, 4, 4, 3600, "Penthouse", "rent", List.of("Terrace", "Gym", "Concierge")),
            new Demo(5, "Heritage Bungalow, 6BHK", "Boat Club Road, Chennai, Tamil Nadu", 45_000_000, 6, 6, 5500, "House", "sale", List.of("Courtyard", "Parking", "Garden")),
            new Demo(6, "Bright 2BHK Family Flat", "Koregaon Park, Pune, Maharashtra", 42_000, 2, 2, 1050, "Flat", "rent", List.of("Lift", "Parking", "Power backup")),
            new Demo(7, "Modern Studio near Metro", "Saket, New Delhi, Delhi", 28_000, 1, 1, 520, "Studio", "rent", List.of("Furnished", "Metro nearby", "Security")));

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        User admin = ensureAdmin();
        if (seedDemo && properties.count() == 0) {
            if (!users.existsByEmailIgnoreCase("demo@example.com")) {
                User demo = new User();
                demo.setName("Demo User");
                demo.setEmail("demo@example.com");
                demo.setPasswordHash(encoder.encode("Demo12345!"));
                users.save(demo);
            }
            for (Demo d : LISTINGS) {
                Property p = new Property();
                p.setTitle(d.title());
                p.setLocation(d.location());
                p.setPrice(d.price());
                p.setBeds(d.beds());
                p.setBaths(d.baths());
                p.setSqft(d.sqft());
                p.setType(d.type());
                p.setPurpose(d.purpose());
                p.setDescription(d.title() + ". A sample listing from Elite Properties with modern finishes and a convenient location.");
                p.setPhone("+91 90000 00000");
                p.setStatus("active");
                p.setOwner(admin);
                p.getAmenities().addAll(d.amenities());
                PropertyImage img = new PropertyImage();
                img.setProperty(p);
                img.setUrl(websiteUrl + "/demo-listings/home-" + d.photo() + ".jpg");
                p.getImages().add(img);
                properties.save(p);
            }
            log.info("Seeded {} sample listings and the demo user (demo@example.com / Demo12345!)", LISTINGS.size());
        }
    }

    private User ensureAdmin() {
        User existing = users.findByEmailIgnoreCase(adminEmail).orElse(null);
        if (existing != null) return existing;
        if (adminPassword == null || adminPassword.length() < 8) {
            log.warn("No admin account exists and ADMIN_PASSWORD is not set (min 8 characters). Admin sign-in is unavailable.");
            return null;
        }
        User a = new User();
        a.setName("Administrator");
        a.setEmail(adminEmail.toLowerCase());
        a.setPasswordHash(encoder.encode(adminPassword));
        a.setRole(Role.ADMIN);
        users.save(a);
        log.info("Created admin account {}", adminEmail);
        return a;
    }
}
