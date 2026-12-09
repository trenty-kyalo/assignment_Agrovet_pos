package com.ndagani.pos.dao;

import com.ndagani.pos.model.User;

import java.sql.SQLException;
import java.util.List;

/**
 * Data Access Object interface for managing application users in the {@code Users} table.
 */
public interface UserDAO {

    /**
     * Finds a user by unique username.
     *
     * @param username login username
     * @return matching {@link User}, or {@code null} if no account matches
     * @throws SQLException if a database access error occurs
     */
    User findByUsername(String username) throws SQLException;

    /**
     * Finds a user by primary key.
     *
     * @param userId unique user identifier
     * @return matching {@link User}, or {@code null} if not found
     * @throws SQLException if a database access error occurs
     */
    User findById(int userId) throws SQLException;

    /**
     * Lists all application users ordered by username.
     *
     * @return list of all users
     * @throws SQLException if a database access error occurs
     */
    List<User> getAllUsers() throws SQLException;

    /**
     * Inserts a new user into the {@code Users} table and returns the generated user ID.
     *
     * @param user user object whose {@code passwordHash} is already salted and hashed
     * @return generated {@code user_id}
     * @throws SQLException if insertion fails or no key is returned
     */
    int addUser(User user) throws SQLException;
}
