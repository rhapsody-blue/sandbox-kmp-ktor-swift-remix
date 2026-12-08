package com.example.taskmanager.server.users

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * argon2id password hashes as PHC strings (`$argon2id$v=19$m=19456,t=2,p=1$<salt>$<hash>`, the
 * parameters of Rust's `argon2` crate that sandbox-swift-axum uses). Hashing is CPU-heavy, so the
 * suspend functions run on [Dispatchers.Default].
 */
object Passwords {
    /** The minimum for new passwords (as in the Rails sandboxes). */
    const val MIN_LENGTH = 8

    /** Longer passwords are rejected without hashing (bounds the work a caller can cause). */
    const val MAX_LENGTH = 1024

    private const val MEMORY_KIB = 19456
    private const val ITERATIONS = 2
    private const val PARALLELISM = 1
    private const val SALT_BYTES = 16
    private const val HASH_BYTES = 32

    private val random = SecureRandom()
    private val encoder = Base64.getEncoder().withoutPadding()
    private val decoder = Base64.getDecoder()

    /** Verifies against a fixed hash for unknown users, so response times don't reveal which emails exist. */
    private val dummyHash by lazy { hash("not a real password: used to equalize timing") }

    fun hash(password: String): String {
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val hash = derive(password, salt, MEMORY_KIB, ITERATIONS, PARALLELISM, HASH_BYTES)
        return "\$argon2id\$v=19\$m=$MEMORY_KIB,t=$ITERATIONS,p=$PARALLELISM\$${encoder.encodeToString(salt)}\$" +
            encoder.encodeToString(hash)
    }

    /** True when [password] matches the PHC string [phc]. A malformed hash never matches. */
    fun verify(password: String, phc: String): Boolean {
        if (password.length > MAX_LENGTH) return false
        val parts = phc.split('$')
        if (parts.size != 6 || parts[1] != "argon2id" || parts[2] != "v=19") return false
        val params = parts[3].split(',').mapNotNull { param ->
            param.split('=', limit = 2).takeIf { it.size == 2 }?.let { (key, value) -> key to value.toIntOrNull() }
        }.toMap()
        val memory = params["m"] ?: return false
        val iterations = params["t"] ?: return false
        val parallelism = params["p"] ?: return false
        return try {
            val salt = decoder.decode(parts[4])
            val expected = decoder.decode(parts[5])
            val actual = derive(password, salt, memory, iterations, parallelism, expected.size)
            MessageDigest.isEqual(expected, actual)
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    suspend fun hashAsync(password: String): String = withContext(Dispatchers.Default) { hash(password) }

    /** Verifies [password] against [phc], or against a dummy hash when there is none (unknown user). */
    suspend fun verifyAsync(password: String, phc: String?): Boolean = withContext(Dispatchers.Default) {
        if (phc != null) {
            verify(password, phc)
        } else {
            verify(password, dummyHash)
            false
        }
    }

    private fun derive(
        password: String,
        salt: ByteArray,
        memoryKib: Int,
        iterations: Int,
        parallelism: Int,
        length: Int,
    ): ByteArray {
        val parameters = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
            .withVersion(Argon2Parameters.ARGON2_VERSION_13)
            .withMemoryAsKB(memoryKib)
            .withIterations(iterations)
            .withParallelism(parallelism)
            .withSalt(salt)
            .build()
        val output = ByteArray(length)
        Argon2BytesGenerator().apply { init(parameters) }.generateBytes(password.toByteArray(Charsets.UTF_8), output)
        return output
    }
}
