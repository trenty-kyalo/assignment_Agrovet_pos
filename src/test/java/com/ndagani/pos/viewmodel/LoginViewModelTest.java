package com.ndagani.pos.viewmodel;

import com.ndagani.pos.config.PasswordUtil;
import com.ndagani.pos.dao.UserDAO;
import com.ndagani.pos.model.User;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LoginViewModelTest {

    private static final class MutableClock extends Clock {
        private Instant current;

        MutableClock(Instant initial) {
            this.current = initial;
        }

        void advanceSeconds(long seconds) {
            current = current.plusSeconds(seconds);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.systemDefault();
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }

    private static final class StubUserDAO implements UserDAO {
        private final Map<String, User> users;

        StubUserDAO(Map<String, User> users) {
            this.users = users;
        }

        @Override
        public User findByUsername(String username) {
            return users.get(username);
        }

        @Override
        public User findById(int userId) {
            return users.values().stream().filter(u -> u.getUserId() == userId).findFirst().orElse(null);
        }

        @Override
        public List<User> getAllUsers() {
            return List.copyOf(users.values());
        }

        @Override
        public int addUser(User user) {
            throw new UnsupportedOperationException();
        }
    }

    @Test
    void shouldLockOutForThirtySecondsAfterThreeFailedAttemptsAndRecoverAfterwards() throws SQLException {
        User cashier = new User(3, "cashier", PasswordUtil.hashPassword("Cashier@123"), "CASHIER", true);
        StubUserDAO dao = new StubUserDAO(Map.of("cashier", cashier));
        MutableClock clock = new MutableClock(Instant.parse("2026-12-09T09:00:00Z"));
        LoginViewModel vm = new LoginViewModel(dao, clock);

        assertNull(vm.authenticate("cashier", "wrong1"));
        assertFalse(vm.isCurrentlyLockedOut());
        assertEquals(1, vm.getFailedAttempts());

        assertNull(vm.authenticate("cashier", "wrong2"));
        assertFalse(vm.isCurrentlyLockedOut());
        assertEquals(2, vm.getFailedAttempts());

        assertNull(vm.authenticate("cashier", "wrong3"));
        assertTrue(vm.isCurrentlyLockedOut());
        assertEquals(30, vm.getRemainingSecondsSnapshot());

        // Even with the right password, login is blocked during the 30-second lockout
        assertNull(vm.authenticate("cashier", "Cashier@123"));

        // After 29 seconds, still locked
        clock.advanceSeconds(29);
        assertTrue(vm.isCurrentlyLockedOut());
        assertEquals(1, vm.getRemainingSecondsSnapshot());

        // After 30 seconds total, lockout expires and valid login succeeds
        clock.advanceSeconds(1);
        assertFalse(vm.isCurrentlyLockedOut());
        User loggedIn = vm.authenticate("cashier", "Cashier@123");
        assertNotNull(loggedIn);
        assertEquals("CASHIER", loggedIn.getRole());
        assertEquals(0, vm.getFailedAttempts());
    }
}
