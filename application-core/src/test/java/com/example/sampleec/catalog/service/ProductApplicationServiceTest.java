package com.example.sampleec.catalog.service;

import com.example.sampleec.catalog.entity.Product;
import com.example.sampleec.catalog.repository.ProductRepository;
import com.example.sampleec.common.exception.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Optional;

import static com.example.sampleec.support.TestProducts.product;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductApplicationServiceTest {

    @Mock
    ProductRepository productRepository;

    @InjectMocks
    ProductApplicationService productApplicationService;

    @Test
    @DisplayName("カテゴリ指定なし: ページ番号から offset を計算して全件から取得する")
    void getsAllProductsWithPaging() {
        List<Product> items = List.of(product("p-7", "100", 1), product("p-8", "200", 1));
        when(productRepository.findAll(6, 6)).thenReturn(items);
        when(productRepository.countAll()).thenReturn(8L);

        ProductListResult result = productApplicationService.getProducts(2, 6, null);

        assertThat(result.items()).isEqualTo(items);
        assertThat(result.total()).isEqualTo(8L);
        assertThat(result.page()).isEqualTo(2);
        assertThat(result.perPage()).isEqualTo(6);
        verify(productRepository, never()).findByCategory(anyString(), anyInt(), anyInt());
    }

    @Test
    @DisplayName("1 ページ目は offset 0 で取得する")
    void firstPageStartsAtZero() {
        when(productRepository.findAll(0, 4)).thenReturn(List.of());
        when(productRepository.countAll()).thenReturn(0L);

        ProductListResult result = productApplicationService.getProducts(1, 4, null);

        assertThat(result.items()).isEmpty();
        assertThat(result.total()).isZero();
    }

    @Test
    @DisplayName("カテゴリ指定あり: カテゴリで絞り込んで取得・件数集計する")
    void getsProductsByCategory() {
        List<Product> items = List.of(product("p-1", "100", 1));
        when(productRepository.findByCategory("furniture", 0, 6)).thenReturn(items);
        when(productRepository.countByCategory("furniture")).thenReturn(1L);

        ProductListResult result = productApplicationService.getProducts(1, 6, "furniture");

        assertThat(result.items()).isEqualTo(items);
        assertThat(result.total()).isEqualTo(1L);
        verify(productRepository, never()).findAll(anyInt(), anyInt());
        verify(productRepository, never()).countAll();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    @DisplayName("カテゴリが null・空・空白のみの場合は全件扱いになる")
    void blankCategoryMeansAll(String category) {
        when(productRepository.findAll(0, 6)).thenReturn(List.of());
        when(productRepository.countAll()).thenReturn(0L);

        productApplicationService.getProducts(1, 6, category);

        verify(productRepository).findAll(0, 6);
        verify(productRepository, never()).findByCategory(anyString(), anyInt(), anyInt());
    }

    @Test
    @DisplayName("商品詳細: 存在すれば返す")
    void getsProduct() {
        Product product = product("p-1", "100", 1);
        when(productRepository.findById("p-1")).thenReturn(Optional.of(product));

        assertThat(productApplicationService.getProduct("p-1")).isSameAs(product);
    }

    @Test
    @DisplayName("商品詳細: 存在しなければ 404")
    void productNotFound() {
        when(productRepository.findById("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productApplicationService.getProduct("missing"))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }
}
