package com.paylink.paylink.account;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherTest {

    private final PasswordHasher hasher = new PasswordHasher();

    @Test
    void hash_shouldNotContainThePlainPassword() {
        String hash = hasher.hash("S3cret-pass");

        assertFalse(hash.contains("S3cret-pass"));
        assertTrue(hash.startsWith("pbkdf2_sha256$"));
    }

    @Test
    void hash_shouldDifferEveryTimeBecauseOfTheSalt() {
        assertNotEquals(
                hasher.hash("S3cret-pass"),
                hasher.hash("S3cret-pass")
        );
    }

    @Test
    void matches_shouldAcceptTheRightPasswordOnly() {
        String hash = hasher.hash("S3cret-pass");

        assertTrue(hasher.matches("S3cret-pass", hash));
        assertFalse(hasher.matches("wrong-pass", hash));
    }

    @Test
    void matches_shouldRejectGarbage() {
        assertFalse(hasher.matches("x", null));
        assertFalse(hasher.matches("x", "not-a-hash"));
        assertFalse(hasher.matches("x", "pbkdf2_sha256$abc$!!$!!"));
    }

    @Test
    void hash_shouldRejectEmptyPassword() {
        assertThrows(IllegalArgumentException.class,
                () -> hasher.hash(""));
    }
}
