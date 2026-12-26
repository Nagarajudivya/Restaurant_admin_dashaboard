package com.restaurantqr.report.dto;

import java.math.BigDecimal;

/** orders counts every order. sales and averageOrderValue include tax and count completed orders only. */
public record SalesSummary(long orders, long completed, long cancelled, long rejected, BigDecimal sales,
                           BigDecimal averageOrderValue) {
}
