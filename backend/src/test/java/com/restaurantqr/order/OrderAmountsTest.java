package com.restaurantqr.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.restaurantqr.order.entity.OrderAmounts;
import java.math.BigDecimal;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class OrderAmountsTest {

    /** frontend/src/features/customer/cart.test.js repeats these cases: both sides must round alike. */
    @ParameterizedTest
    @CsvSource({
            "480.00, 5.00, 24.00, 504.00",
            "0.10, 5.00, 0.01, 0.11", // 0.005 rounds up
            "33.33, 18.00, 6.00, 39.33", // 5.9994
            "99.90, 12.50, 12.49, 112.39", // 12.4875
            "1.10, 2.25, 0.02, 1.12", // 0.02475
            "250.00, 0.00, 0.00, 250.00"
    })
    void addsTaxRoundedToTwoDecimals(BigDecimal subtotal, BigDecimal percent, BigDecimal tax, BigDecimal total) {
        assertThat(OrderAmounts.of(subtotal, percent)).isEqualTo(new OrderAmounts(subtotal, tax, total));
    }
}
