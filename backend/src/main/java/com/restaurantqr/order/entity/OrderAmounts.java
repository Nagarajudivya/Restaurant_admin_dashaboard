package com.restaurantqr.order.entity;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** The amounts of an order, always calculated here from database prices. */
public record OrderAmounts(BigDecimal subtotal, BigDecimal tax, BigDecimal total) {

    /** Tax is added to the menu prices and rounded once, on the whole order. */
    public static OrderAmounts of(BigDecimal subtotal, BigDecimal taxPercent) {
        BigDecimal tax = subtotal.multiply(taxPercent).movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
        return new OrderAmounts(subtotal, tax, subtotal.add(tax));
    }
}
