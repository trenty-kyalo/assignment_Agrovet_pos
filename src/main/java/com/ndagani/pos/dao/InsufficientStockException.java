package com.ndagani.pos.dao;

import java.sql.SQLException;

/**
 * Thrown when a sale or stock deduction attempts to consume more units than are currently available.
 */
public class InsufficientStockException extends SQLException {

    public InsufficientStockException(String message) {
        super(message);
    }
}
