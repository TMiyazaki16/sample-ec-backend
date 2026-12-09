package com.example.sampleec.order.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.List;

import static com.example.sampleec.support.TestProducts.product;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Order エンティティは合計金額の計算ロジックを持たない（計算は OrderApplicationService が行う）。
 * ここではエンティティが保証している性質（値の保持・値オブジェクトとしての等価性・ステータス表現）を確認する。
 */
class OrderTest {

    private static Order order(String id, List<OrderItem> items) {
        return Order.builder()
                .id(id)
                .buyerId("user-1")
                .items(items)
                .totalPrice(new BigDecimal("2000"))
                .status(OrderStatus.PENDING)
                .build();
    }

    @Test
    @DisplayName("注文明細は確定時の単価を保持し、商品の価格とは独立している")
    void orderItemKeepsUnitPriceSnapshot() {
        OrderItem item = OrderItem.builder()
                .id("i-1")
                .product(product("p-1", "1200", 10))
                .quantity(2)
                .unitPrice(new BigDecimal("1000"))
                .build();

        assertThat(item.getUnitPrice()).isEqualByComparingTo("1000");
        assertThat(item.getProduct().getPrice()).isEqualByComparingTo("1200");
    }

    @Test
    @DisplayName("同じ値を持つ Order は等価（@Value による値の等価性）")
    void equalityByValue() {
        List<OrderItem> items = List.of(OrderItem.builder().id("i-1").quantity(1)
                .unitPrice(BigDecimal.TEN).build());

        assertThat(order("o-1", items)).isEqualTo(order("o-1", items));
        assertThat(order("o-1", items)).isNotEqualTo(order("o-2", items));
    }

    @ParameterizedTest
    @CsvSource({"PENDING,pending", "CONFIRMED,confirmed", "SHIPPED,shipped", "DELIVERED,delivered"})
    @DisplayName("ステータスはフロントエンドの型定義に合わせた小文字で表現される")
    void statusLowerCaseValue(OrderStatus status, String expected) {
        assertThat(status.toLowerCaseValue()).isEqualTo(expected);
    }
}
