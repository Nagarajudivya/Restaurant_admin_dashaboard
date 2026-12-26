package com.restaurantqr.demo;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Locale;
import java.util.Optional;

/** Reads the food photos in resources/demo. CREDITS.md there names their sources. */
final class DemoPictures {

    private DemoPictures() {
    }

    /** "Dal Makhani" is dal-makhani.jpg. Empty when the dish has no photo, as on many real menus. */
    static Optional<byte[]> of(String name) {
        String file = "/demo/" + name.toLowerCase(Locale.ROOT).replace(' ', '-') + ".jpg";
        try (InputStream input = DemoPictures.class.getResourceAsStream(file)) {
            return input == null ? Optional.empty() : Optional.of(input.readAllBytes());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
