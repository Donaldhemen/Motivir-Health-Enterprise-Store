package com.motivir.store.catalogue.domain;

public enum StockStatus {
    IN_STOCK,
    LOW_STOCK,
    OUT_OF_STOCK;

    private static final int LOW_STOCK_THRESHOLD = 5;

    public static StockStatus fromStock(int stock) {
        if (stock <= 0) {
            return OUT_OF_STOCK;
        }
        if (stock <= LOW_STOCK_THRESHOLD) {
            return LOW_STOCK;
        }
        return IN_STOCK;
    }
}

