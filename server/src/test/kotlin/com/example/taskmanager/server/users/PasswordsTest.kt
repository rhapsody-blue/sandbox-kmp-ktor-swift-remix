package com.example.taskmanager.server.users

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PasswordsTest {
    @Test
    fun hashesVerifyOnlyTheSamePassword() {
        val hash = Passwords.hash("correct horse")
        assertTrue(hash.startsWith("\$argon2id\$v=19\$m=19456,t=2,p=1\$"), hash)
        assertTrue(Passwords.verify("correct horse", hash))
        assertFalse(Passwords.verify("wrong horse", hash))
        assertFalse(Passwords.verify("correct horse", "not a phc string"))
        assertFalse(Passwords.verify("x".repeat(Passwords.MAX_LENGTH + 1), hash))
    }

    @Test
    fun normalizesEmails() {
        assertEquals("alice@example.com", normalizeEmail("  Alice@Example.COM "))
    }
}
