package com.restaurantqr.report.dto;

import java.math.BigDecimal;

/** month looks like 2026-12. */
public record MonthlySales(String month, long orders, BigDecimal sales) {
}
