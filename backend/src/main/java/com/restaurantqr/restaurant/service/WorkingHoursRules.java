package com.restaurantqr.restaurant.service;

import com.restaurantqr.common.exception.InvalidFieldException;
import com.restaurantqr.restaurant.dto.WorkingHoursDto.Period;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/** Checks a week by turning each period into minutes counted from Monday 00:00. */
public final class WorkingHoursRules {

    private static final int DAY = 24 * 60;
    private static final int WEEK = 7 * DAY;

    private WorkingHoursRules() {
    }

    private record Span(int start, int end) {
    }

    static void check(List<Period> periods) {
        List<Span> spans = periods.stream().map(WorkingHoursRules::toSpan)
                .sorted(Comparator.comparingInt(Span::start)).toList();
        for (int i = 0; i < spans.size(); i++) {
            // The last period is compared with the first one of the next week (Sunday night to Monday).
            boolean last = i == spans.size() - 1;
            int nextStart = last ? spans.get(0).start() + WEEK : spans.get(i + 1).start();
            if (spans.get(i).end() > nextStart) {
                throw new InvalidFieldException("hours", "Opening periods must not overlap");
            }
        }
    }

    /** The time must already be in the restaurant's timezone. A closing time itself counts as closed. */
    public static boolean isOpen(List<Period> periods, LocalDateTime time) {
        int now = (time.getDayOfWeek().getValue() - 1) * DAY + time.toLocalTime().toSecondOfDay() / 60;
        return periods.stream().map(WorkingHoursRules::toSpan)
                // Early on Monday, a period that began on Sunday night is found one week later.
                .anyMatch(span -> contains(span, now) || contains(span, now + WEEK));
    }

    private static boolean contains(Span span, int minute) {
        return span.start() <= minute && minute < span.end();
    }

    private static Span toSpan(Period period) {
        if (period.opensAt().equals(period.closesAt())) {
            throw new InvalidFieldException("hours", "Opening and closing time must be different");
        }
        int start = (period.dayOfWeek() - 1) * DAY + period.opensAt().toSecondOfDay() / 60;
        int length = (period.closesAt().toSecondOfDay() - period.opensAt().toSecondOfDay()) / 60;
        return new Span(start, start + (length > 0 ? length : length + DAY));
    }
}
