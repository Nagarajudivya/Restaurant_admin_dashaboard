package com.restaurantqr.report.controller;

import com.restaurantqr.common.exception.BadRequestException;
import com.restaurantqr.report.dto.CategorySales;
import com.restaurantqr.report.dto.DailySales;
import com.restaurantqr.report.dto.ItemSales;
import com.restaurantqr.report.dto.MonthlySales;
import com.restaurantqr.report.dto.SalesSummary;
import com.restaurantqr.report.repository.ReportQueries;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Owners only. Reports only read, so there is no service class between this and the queries. */
@RestController
@RequestMapping("/api/v1/restaurants/{restaurantId}/reports")
@PreAuthorize("@restaurantAccess.isOwner(#restaurantId)")
@RequiredArgsConstructor
public class ReportController {

    private static final int MAX_DAYS = 366;

    private final ReportQueries reports;

    @GetMapping("/summary")
    public SalesSummary summary(@PathVariable Long restaurantId, @RequestParam LocalDate from,
                                @RequestParam LocalDate to) {
        requireValidPeriod(from, to);
        return reports.summary(restaurantId, from, to);
    }

    @GetMapping("/daily")
    public List<DailySales> daily(@PathVariable Long restaurantId, @RequestParam LocalDate from,
                                  @RequestParam LocalDate to) {
        requireValidPeriod(from, to);
        return reports.daily(restaurantId, from, to);
    }

    @GetMapping("/monthly")
    public List<MonthlySales> monthly(@PathVariable Long restaurantId,
                                      @RequestParam @Min(2000) @Max(2999) int year) {
        return reports.monthly(restaurantId, LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
    }

    @GetMapping("/popular-items")
    public List<ItemSales> popularItems(@PathVariable Long restaurantId, @RequestParam LocalDate from,
                                        @RequestParam LocalDate to,
                                        @RequestParam(defaultValue = "10") @Min(1) @Max(100) int limit) {
        requireValidPeriod(from, to);
        return reports.popularItems(restaurantId, from, to, limit);
    }

    @GetMapping("/categories")
    public List<CategorySales> categories(@PathVariable Long restaurantId, @RequestParam LocalDate from,
                                          @RequestParam LocalDate to) {
        requireValidPeriod(from, to);
        return reports.categories(restaurantId, from, to);
    }

    private static void requireValidPeriod(LocalDate from, LocalDate to) {
        if (from.isAfter(to) || ChronoUnit.DAYS.between(from, to) > MAX_DAYS) {
            throw new BadRequestException("INVALID_PERIOD",
                    "The first date must not be after the last, and they can be at most 366 days apart.");
        }
    }
}
