package com.restaurantqr.report.dto;

import java.math.BigDecimal;

public record ItemSales(Long menuItemId, String name, long quantity, BigDecimal sales) {
}
