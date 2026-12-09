package com.ndagani.pos.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordUtilTest {

    @Test
    void shouldHashAndVerifyWithUniqueSalts() {
        String hash1 = PasswordUtil.hashPassword("Secret123!");
        String hash2 = PasswordUtil.hashPassword("Secret123!");

        assertNotEquals(hash1, hash2, "Each hash call should use a unique random salt");
        assertTrue(hash1.startsWith("PBKDF2$"));
        assertTrue(PasswordUtil.verifyPassword("Secret123!", hash1));
        assertTrue(PasswordUtil.verifyPassword("Secret123!", hash2));
        assertFalse(PasswordUtil.verifyPassword("WrongPassword", hash1));
        assertFalse(PasswordUtil.verifyPassword("", hash1));
        assertFalse(PasswordUtil.verifyPassword("Secret123!", "invalid-format"));
    }
}
