package com.example.sampleec.order.service;

import com.example.sampleec.catalog.entity.Product;
import com.example.sampleec.catalog.repository.ProductRepository;
import com.example.sampleec.common.exception.BusinessException;
import com.example.sampleec.order.entity.Order;
import com.example.sampleec.order.entity.OrderItem;
import com.example.sampleec.order.entity.OrderStatus;
import com.example.sampleec.order.repository.OrderRepository;
import com.example.sampleec.order.service.OrderApplicationService.OrderItemRequest;
import com.example.sampleec.order.service.domain.StockDomainService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static com.example.sampleec.support.TestProducts.product;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderApplicationServiceTest {

    @Mock
    OrderRepository orderRepository;

    @Mock
    ProductRepository productRepository;

    @Mock
    StockDomainService stockDomainService;

    @InjectMocks
    OrderApplicationService orderApplicationService;

    @Test
    @DisplayName("正常な注文: 在庫を減らし、合計金額を計算して PENDING で保存する")
    void createsOrder() {
        Product chair = product("p-1", "45000", 10);
        Product stand = product("p-2", "8500", 10);
        when(productRepository.findById("p-1")).thenReturn(Optional.of(chair));
        when(productRepository.findById("p-2")).thenReturn(Optional.of(stand));

        Order order = orderApplicationService.createOrder("user-1",
                List.of(new OrderItemRequest("p-1", 1), new OrderItemRequest("p-2", 2)));

        // 45000 * 1 + 8500 * 2
        assertThat(order.getTotalPrice()).isEqualByComparingTo("62000");
        assertThat(order.getBuyerId()).isEqualTo("user-1");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(order.getId()).isNotBlank();
        assertThat(order.getCreatedAt()).isNotNull();
        assertThat(order.getItems())
                .extracting(i -> i.getProduct().getId(), OrderItem::getQuantity, OrderItem::getUnitPrice)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("p-1", 1, new BigDecimal("45000")),
                        org.assertj.core.groups.Tuple.tuple("p-2", 2, new BigDecimal("8500")));
        assertThat(order.getItems()).extracting(OrderItem::getId).doesNotHaveDuplicates();

        verify(stockDomainService).validateAndDeductStock(chair, 1);
        verify(stockDomainService).validateAndDeductStock(stand, 2);

        ArgumentCaptor<Order> saved = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(saved.capture());
        assertThat(saved.getValue()).isSameAs(order);
    }

    @Test
    @DisplayName("小数を含む価格でも BigDecimal で誤差なく合計する")
    void computesTotalWithDecimalPrices() {
        when(productRepository.findById("p-1")).thenReturn(Optional.of(product("p-1", "0.10", 100)));
        when(productRepository.findById("p-2")).thenReturn(Optional.of(product("p-2", "0.20", 100)));

        Order order = orderApplicationService.createOrder("user-1",
                List.of(new OrderItemRequest("p-1", 3), new OrderItemRequest("p-2", 1)));

        assertThat(order.getTotalPrice()).isEqualByComparingTo("0.50");
    }

    @Test
    @DisplayName("在庫不足の場合は例外をそのまま伝播し、注文を保存しない")
    void failsWhenStockInsufficient() {
        Product product = product("p-1", "1000", 1);
        when(productRepository.findById("p-1")).thenReturn(Optional.of(product));
        doThrow(new BusinessException(HttpStatus.BAD_REQUEST, "在庫不足"))
                .when(stockDomainService).validateAndDeductStock(product, 5);

        assertThatThrownBy(() -> orderApplicationService.createOrder("user-1",
                List.of(new OrderItemRequest("p-1", 5))))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

        verify(orderRepository, never()).save(any());
    }

    @Test
    @DisplayName("存在しない商品を含む場合は 404 で失敗し、在庫も注文も更新しない")
    void failsWhenProductNotFound() {
        when(productRepository.findById("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderApplicationService.createOrder("user-1",
                List.of(new OrderItemRequest("missing", 1))))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(e.getMessage()).contains("missing");
                });

        verify(stockDomainService, never()).validateAndDeductStock(any(), anyInt());
        verify(orderRepository, never()).save(any());
    }

    @Test
    @DisplayName("注文履歴は購入者 ID でリポジトリから取得する")
    void getsOrdersByBuyer() {
        Order order = Order.builder().id("o-1").buyerId("user-1").items(List.of())
                .totalPrice(BigDecimal.ZERO).status(OrderStatus.PENDING).build();
        when(orderRepository.findByBuyerId("user-1")).thenReturn(List.of(order));

        assertThat(orderApplicationService.getOrders("user-1")).containsExactly(order);
    }
}
