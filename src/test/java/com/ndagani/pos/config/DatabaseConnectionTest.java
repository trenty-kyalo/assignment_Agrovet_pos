package com.ndagani.pos.config;

import org.junit.jupiter.api.Test;
import java.sql.Connection;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseConnectionTest {

    @Test
    void shouldConnectToDatabase() throws Exception {
        try (Connection connection =
                     Databaseconnection.getConnection()) {

            assertNotNull(connection);
            assertTrue(connection.isValid(2));
        }
    }
}