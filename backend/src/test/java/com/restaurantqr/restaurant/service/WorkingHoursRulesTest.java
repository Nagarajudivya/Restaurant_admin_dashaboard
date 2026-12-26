package com.restaurantqr.restaurant.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.restaurantqr.common.exception.InvalidFieldException;
import com.restaurantqr.restaurant.dto.WorkingHoursDto.Period;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Each period is written as day/opens/closes. */
class WorkingHoursRulesTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "1/11:00/15:00 1/18:00/23:00", // lunch and dinner
            "1/11:00/15:00 1/15:00/23:00", // touching
            "5/18:00/02:00 6/02:00/10:00", // past midnight, next day starts as it ends
            "7/18:00/02:00 1/11:00/15:00", // Sunday night into Monday
    })
    void acceptsSeparatePeriods(String week) {
        assertThatCode(() -> WorkingHoursRules.check(parse(week))).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "1/11:00/15:00 1/14:00/23:00",
            "5/18:00/02:00 6/01:00/10:00", // overlap after midnight
            "7/18:00/02:00 1/01:00/05:00", // overlap across the end of the week
            "1/11:00/11:00", // no length
    })
    void rejectsOverlapsAndEmptyPeriods(String week) {
        assertThatThrownBy(() -> WorkingHoursRules.check(parse(week))).isInstanceOf(InvalidFieldException.class);
    }

    /** 2026-12-21 is a Monday. */
    @ParameterizedTest
    @CsvSource({
            "1/11:00/15:00, 2026-12-21T10:59, false",
            "1/11:00/15:00, 2026-12-21T11:00, true",
            "1/11:00/15:00, 2026-12-21T15:00, false",
            "1/11:00/15:00, 2026-12-22T12:00, false",
            "5/18:00/02:00, 2026-12-26T01:59, true", // Friday night, now Saturday
            "5/18:00/02:00, 2026-12-26T02:00, false",
            "7/18:00/02:00, 2026-12-21T01:00, true", // Sunday night, now Monday
    })
    void knowsWhetherTheRestaurantIsOpen(String week, LocalDateTime time, boolean expected) {
        assertThat(WorkingHoursRules.isOpen(parse(week), time)).isEqualTo(expected);
    }

    private static List<Period> parse(String week) {
        return Arrays.stream(week.split(" ")).map(text -> text.split("/"))
                .map(p -> new Period(Integer.valueOf(p[0]), LocalTime.parse(p[1]), LocalTime.parse(p[2])))
                .toList();
    }
}
