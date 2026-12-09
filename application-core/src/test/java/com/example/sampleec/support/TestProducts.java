package com.example.sampleec.support;

import com.example.sampleec.catalog.entity.Currency;
import com.example.sampleec.catalog.entity.Product;

import java.math.BigDecimal;

/**
 * テスト用の商品データを組み立てるヘルパー。
 */
public final class TestProducts {

    private TestProducts() {
    }

    public static Product product(String id, String price, int stock) {
        return product(id, price, stock, 1);
    }

    public static Product product(String id, String price, int stock, int version) {
        return Product.builder()
                .id(id)
                .name("商品-" + id)
                .description("説明")
                .price(new BigDecimal(price))
                .currency(Currency.JPY)
                .stock(stock)
                .category("furniture")
                .imageUrl("https://example.com/" + id + ".png")
                .version(version)
                .build();
    }
}
