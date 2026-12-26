package com.restaurantqr.report.dto;

import java.math.BigDecimal;

public record CategorySales(String category, long quantity, BigDecimal sales) {
}
