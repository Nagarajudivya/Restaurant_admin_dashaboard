package com.restaurantqr.restaurant.service;

import com.restaurantqr.restaurant.repository.RestaurantRepository;
import java.text.Normalizer;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Turns "Café Green Leaf" into "cafe-green-leaf" for use in URLs. */
@Component
@RequiredArgsConstructor
public class SlugGenerator {

    private static final int MAX_BASE_LENGTH = 60;

    private final RestaurantRepository restaurants;

    public String generate(String name) {
        String base = toBase(name);
        String slug = base;
        while (restaurants.existsBySlug(slug)) {
            slug = base + "-" + UUID.randomUUID().toString().substring(0, 6);
        }
        return slug;
    }

    static String toBase(String name) {
        String base = Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-");
        if (base.length() > MAX_BASE_LENGTH) {
            base = base.substring(0, MAX_BASE_LENGTH);
        }
        base = base.replaceAll("^-+|-+$", "");
        // Names written entirely in another script, such as Hindi, leave nothing behind.
        return base.isEmpty() ? "restaurant" : base;
    }
}
