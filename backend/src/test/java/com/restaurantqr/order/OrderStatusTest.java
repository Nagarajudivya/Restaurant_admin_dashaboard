package com.restaurantqr.order;

import static com.restaurantqr.order.entity.OrderStatus.ACCEPTED;
import static com.restaurantqr.order.entity.OrderStatus.CANCELLED;
import static com.restaurantqr.order.entity.OrderStatus.COMPLETED;
import static com.restaurantqr.order.entity.OrderStatus.NEW;
import static com.restaurantqr.order.entity.OrderStatus.PREPARING;
import static com.restaurantqr.order.entity.OrderStatus.READY;
import static com.restaurantqr.order.entity.OrderStatus.REJECTED;
import static com.restaurantqr.order.entity.OrderStatus.SERVED;
import static org.assertj.core.api.Assertions.assertThat;

import com.restaurantqr.order.entity.OrderStatus;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class OrderStatusTest {

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED = Map.of(
            NEW, Set.of(ACCEPTED, REJECTED, CANCELLED),
            ACCEPTED, Set.of(PREPARING, CANCELLED),
            PREPARING, Set.of(READY, CANCELLED),
            READY, Set.of(SERVED),
            SERVED, Set.of(COMPLETED));

    /** Checks all 64 combinations, so a forbidden step cannot slip in unnoticed. */
    @ParameterizedTest
    @EnumSource
    void allowsOnlyTheStepsInTheBlueprint(OrderStatus from) {
        for (OrderStatus to : OrderStatus.values()) {
            assertThat(from.canBecome(to)).as("%s to %s", from, to)
                    .isEqualTo(ALLOWED.getOrDefault(from, Set.of()).contains(to));
        }
    }
}
