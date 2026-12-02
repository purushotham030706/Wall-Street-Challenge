package com.wsc.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherTest {

    @Test
    void hashesWithBcryptAndVerifiesMatchingPassword() {
        String raw = "TraderPass#2026";
        String hash = PasswordHasher.hash(raw);

        assertNotEquals(raw, hash);
        assertTrue(hash.startsWith("$2a$12$"));
        assertTrue(PasswordHasher.verify(raw, hash));
        assertFalse(PasswordHasher.verify("WrongPass#2026", hash));
        assertFalse(PasswordHasher.verify(null, hash));
        assertFalse(PasswordHasher.verify("", hash));
        assertFalse(PasswordHasher.verify(raw, null));
    }

    @Test
    void enforcesEightToSeventyTwoUtf8ByteBounds() {
        assertThrows(IllegalArgumentException.class, () -> PasswordHasher.validatePasswordLength("short7"));
        assertThrows(IllegalArgumentException.class, () -> PasswordHasher.validatePasswordLength("a".repeat(73)));
        // 19 4-byte emojis = 76 UTF-8 bytes even though length < 72 UTF-16 code units
        assertThrows(IllegalArgumentException.class, () -> PasswordHasher.validatePasswordLength("\uD83D\uDE80".repeat(19)));

        PasswordHasher.validatePasswordLength("exact8ch");
        PasswordHasher.validatePasswordLength("b".repeat(72));
    }
}
