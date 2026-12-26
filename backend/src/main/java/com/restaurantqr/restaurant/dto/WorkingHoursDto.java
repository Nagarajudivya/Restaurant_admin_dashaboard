package com.restaurantqr.restaurant.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.restaurantqr.restaurant.entity.WorkingHours;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalTime;
import java.util.List;

public record WorkingHoursDto(@NotNull @Size(max = 35) List<@NotNull @Valid Period> hours) {

    public record Period(
            @NotNull @Min(1) @Max(7) Integer dayOfWeek,
            @NotNull @JsonFormat(pattern = "HH:mm") LocalTime opensAt,
            @NotNull @JsonFormat(pattern = "HH:mm") LocalTime closesAt) {
    }

    public static WorkingHoursDto from(List<WorkingHours> hours) {
        return new WorkingHoursDto(hours.stream()
                .map(h -> new Period(h.getDayOfWeek(), h.getOpensAt(), h.getClosesAt()))
                .toList());
    }
}
