package com.ndagani.pos.dao;

import com.ndagani.pos.config.Databaseconnection;
import com.ndagani.pos.model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC implementation of {@link UserDAO} using {@link PreparedStatement} for all queries.
 */
public class UserDAOimpl implements UserDAO {

    /**
     * {@inheritDoc}
     */
    @Override
    public User findByUsername(String username) throws SQLException {
        if (username == null || username.isBlank()) {
            return null;
        }

        String sql = "SELECT user_id, username, password_hash, role, is_active "
                + "FROM Users WHERE username = ?";

        try (Connection connection = Databaseconnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, username.trim());

            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return mapUser(result);
                }
            }
        }
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public User findById(int userId) throws SQLException {
        String sql = "SELECT user_id, username, password_hash, role, is_active "
                + "FROM Users WHERE user_id = ?";

        try (Connection connection = Databaseconnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, userId);

            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return mapUser(result);
                }
            }
        }
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<User> getAllUsers() throws SQLException {
        List<User> users = new ArrayList<>();
        String sql = "SELECT user_id, username, password_hash, role, is_active "
                + "FROM Users ORDER BY username ASC";

        try (Connection connection = Databaseconnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            while (result.next()) {
                users.add(mapUser(result));
            }
        }
        return users;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int addUser(User user) throws SQLException {
        String sql = "INSERT INTO Users (username, password_hash, role, is_active) VALUES (?, ?, ?, ?)";

        try (Connection connection = Databaseconnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            statement.setString(1, user.getUsername());
            statement.setString(2, user.getPasswordHash());
            statement.setString(3, user.getRole());
            statement.setBoolean(4, user.isActive());

            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        }
        throw new SQLException("Creating user failed. No ID returned.");
    }

    private User mapUser(ResultSet result) throws SQLException {
        return new User(
                result.getInt("user_id"),
                result.getString("username"),
                result.getString("password_hash"),
                result.getString("role"),
                result.getBoolean("is_active")
        );
    }
}
