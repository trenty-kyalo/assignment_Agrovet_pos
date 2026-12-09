package com.ndagani.pos.viewmodel;

import com.ndagani.pos.config.PasswordUtil;
import com.ndagani.pos.dao.UserDAO;
import com.ndagani.pos.dao.UserDAOimpl;
import com.ndagani.pos.model.User;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * ViewModel for the login screen, managing authentication, PBKDF2 password verification,
 * and the 30-second lockout after three consecutive failed login attempts.
 */
public class LoginViewModel {

    public static final int MAX_FAILED_ATTEMPTS = 3;
    public static final int LOCKOUT_SECONDS = 30;

    private final UserDAO userDAO;
    private final Clock clock;

    private final StringProperty username = new SimpleStringProperty("");
    private final StringProperty password = new SimpleStringProperty("");
    private final StringProperty statusMessage = new SimpleStringProperty("");
    private final BooleanProperty lockedOut = new SimpleBooleanProperty(false);
    private final IntegerProperty remainingLockSeconds = new SimpleIntegerProperty(0);
    private final BooleanProperty busy = new SimpleBooleanProperty(false);

    private int failedAttempts = 0;
    private Instant lockoutEnd = null;

    public LoginViewModel() {
        this(new UserDAOimpl(), Clock.systemDefaultZone());
    }

    public LoginViewModel(UserDAO userDAO, Clock clock) {
        this.userDAO = Objects.requireNonNull(userDAO, "userDAO must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    /**
     * Authenticates a user against the database and enforces the 3-attempt, 30-second lockout rule.
     *
     * @param enteredUsername entered username
     * @param enteredPassword entered plain-text password
     * @return authenticated {@link User} if credentials are valid, or {@code null} if invalid or locked out
     * @throws SQLException if querying the database fails
     */
    public User authenticate(String enteredUsername, String enteredPassword) throws SQLException {
        if (isCurrentlyLockedOut()) {
            return null;
        }

        if (enteredUsername == null || enteredUsername.isBlank()
                || enteredPassword == null || enteredPassword.isEmpty()) {
            recordFailure("Please enter both username and password.");
            return null;
        }

        User user = userDAO.findByUsername(enteredUsername.trim());
        if (user == null || !user.isActive()
                || !PasswordUtil.verifyPassword(enteredPassword, user.getPasswordHash())) {
            recordFailure("Invalid username or password.");
            return null;
        }

        failedAttempts = 0;
        lockoutEnd = null;
        return user;
    }

    /**
     * Updates observable lockout properties from the injected {@link Clock}.
     * Call this on the JavaFX Application Thread (for example, once per second via a Timeline).
     *
     * @return {@code true} if still locked out; {@code false} if unlocked
     */
    public boolean refreshLockoutState() {
        if (lockoutEnd == null) {
            lockedOut.set(false);
            remainingLockSeconds.set(0);
            return false;
        }

        long remainingMillis = Duration.between(clock.instant(), lockoutEnd).toMillis();
        if (remainingMillis <= 0) {
            lockoutEnd = null;
            failedAttempts = 0;
            lockedOut.set(false);
            remainingLockSeconds.set(0);
            return false;
        }

        int seconds = (int) Math.ceil(remainingMillis / 1000.0);
        lockedOut.set(true);
        remainingLockSeconds.set(seconds);
        return true;
    }

    public boolean isCurrentlyLockedOut() {
        return lockoutEnd != null && clock.instant().isBefore(lockoutEnd);
    }

    public int getRemainingSecondsSnapshot() {
        if (!isCurrentlyLockedOut()) {
            return 0;
        }
        long millis = Duration.between(clock.instant(), lockoutEnd).toMillis();
        return (int) Math.max(1, Math.ceil(millis / 1000.0));
    }

    public int getFailedAttempts() {
        return failedAttempts;
    }

    private void recordFailure(String baseMessage) {
        failedAttempts++;
        if (failedAttempts >= MAX_FAILED_ATTEMPTS) {
            lockoutEnd = clock.instant().plusSeconds(LOCKOUT_SECONDS);
            lastFailureMessage = "Too many failed attempts. Login disabled for " + LOCKOUT_SECONDS + " seconds.";
        } else {
            int remainingTries = MAX_FAILED_ATTEMPTS - failedAttempts;
            lastFailureMessage = baseMessage + " (" + remainingTries + " attempt"
                    + (remainingTries == 1 ? "" : "s") + " remaining)";
        }
    }

    private volatile String lastFailureMessage = "";

    public String getLastFailureMessage() {
        return lastFailureMessage;
    }

    public StringProperty usernameProperty() {
        return username;
    }

    public StringProperty passwordProperty() {
        return password;
    }

    public StringProperty statusMessageProperty() {
        return statusMessage;
    }

    public BooleanProperty lockedOutProperty() {
        return lockedOut;
    }

    public IntegerProperty remainingLockSecondsProperty() {
        return remainingLockSeconds;
    }

    public BooleanProperty busyProperty() {
        return busy;
    }
}
