package com.motivir.store.catalogue.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class StockStatusTest {

    @Test
    void returnsOutOfStockWhenStockIsZeroOrNegative() {
        assertThat(StockStatus.fromStock(0)).isEqualTo(StockStatus.OUT_OF_STOCK);
        assertThat(StockStatus.fromStock(-3)).isEqualTo(StockStatus.OUT_OF_STOCK);
    }

    @Test
    void returnsLowStockWhenStockIsBetweenOneAndFive() {
        assertThat(StockStatus.fromStock(1)).isEqualTo(StockStatus.LOW_STOCK);
        assertThat(StockStatus.fromStock(5)).isEqualTo(StockStatus.LOW_STOCK);
    }

    @Test
    void returnsInStockWhenStockExceedsFive() {
        assertThat(StockStatus.fromStock(6)).isEqualTo(StockStatus.IN_STOCK);
        assertThat(StockStatus.fromStock(50)).isEqualTo(StockStatus.IN_STOCK);
    }
}
