package com.ndagani.pos.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class Databaseconnection {

    private static final String URL = System.getenv("DB_URL");
    private static final String USERNAME = System.getenv("DB_USERNAME");
    private static final String PASSWORD = System.getenv("DB_PASSWORD");

    private Databaseconnection() {
        // Prevent object instantiation.
    }

    public static Connection getConnection() throws SQLException {

        if (URL == null || USERNAME == null || PASSWORD == null) {
            throw new SQLException(
                "Database environment variables are not configured.please set DB_URL, DB_USERNAME, and DB_PASSWORD in your environment."
            );
        }

        return DriverManager.getConnection(URL, USERNAME, PASSWORD);
    }
}