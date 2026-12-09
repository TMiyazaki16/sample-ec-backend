package com.example.sampleec.order.service.domain;

import com.example.sampleec.catalog.entity.Product;
import com.example.sampleec.catalog.repository.ProductRepository;
import com.example.sampleec.common.exception.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import static com.example.sampleec.support.TestProducts.product;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StockDomainServiceTest {

    @Mock
    ProductRepository productRepository;

    @InjectMocks
    StockDomainService stockDomainService;

    @Test
    @DisplayName("在庫が足りる場合は楽観ロック付きで在庫を減らす")
    void deductsStockWhenSufficient() {
        Product product = product("p-1", "1000", 10, 3);
        when(productRepository.updateStockWithLock("p-1", 4, 3)).thenReturn(1);

        assertThatCode(() -> stockDomainService.validateAndDeductStock(product, 4))
                .doesNotThrowAnyException();

        verify(productRepository).updateStockWithLock("p-1", 4, 3);
    }

    @Test
    @DisplayName("在庫ちょうどの数量は購入できる")
    void allowsQuantityEqualToStock() {
        Product product = product("p-1", "1000", 5);
        when(productRepository.updateStockWithLock("p-1", 5, 1)).thenReturn(1);

        assertThatCode(() -> stockDomainService.validateAndDeductStock(product, 5))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("在庫が足りない場合は 400 で失敗し、在庫を更新しない")
    void rejectsWhenStockInsufficient() {
        Product product = product("p-1", "1000", 2);

        assertThatThrownBy(() -> stockDomainService.validateAndDeductStock(product, 3))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(e.getMessage()).contains("商品-p-1").contains("在庫が不足");
                });

        verify(productRepository, never()).updateStockWithLock(anyString(), anyInt(), anyInt());
    }

    @Test
    @DisplayName("更新行数が 0（ロック競合）の場合は 409 で失敗する")
    void rejectsWhenOptimisticLockFails() {
        Product product = product("p-1", "1000", 10, 7);
        when(productRepository.updateStockWithLock("p-1", 1, 7)).thenReturn(0);

        assertThatThrownBy(() -> stockDomainService.validateAndDeductStock(product, 1))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }
}
