package com.restaurantqr.report.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DailySales(LocalDate date, long orders, BigDecimal sales) {
}
