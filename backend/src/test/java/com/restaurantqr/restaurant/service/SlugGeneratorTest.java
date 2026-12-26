package com.restaurantqr.restaurant.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.restaurantqr.restaurant.repository.RestaurantRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SlugGeneratorTest {

    @ParameterizedTest
    @CsvSource({
            "Green Leaf, green-leaf",
            "Café & Grill!, cafe-grill",
            "'  A--B  ', a-b",
            "हरा पत्ता, restaurant"
    })
    void createsUrlSafeSlugs(String name, String expected) {
        assertThat(SlugGenerator.toBase(name)).isEqualTo(expected);
    }

    @Test
    void shortensLongNamesWithoutLeavingADashAtTheEnd() {
        assertThat(SlugGenerator.toBase("a".repeat(59) + " kitchen")).isEqualTo("a".repeat(59));
    }

    @Test
    void addsASuffixWhenTheSlugIsTaken() {
        RestaurantRepository restaurants = mock();
        when(restaurants.existsBySlug("green-leaf")).thenReturn(true);

        assertThat(new SlugGenerator(restaurants).generate("Green Leaf")).matches("green-leaf-[0-9a-f]{6}");
    }
}
