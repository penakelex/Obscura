package org.penakelex.obscura.security

import com.password4j.Argon2Function
import com.password4j.BcryptFunction
import com.password4j.HashingFunction
import com.password4j.PBKDF2Function
import com.password4j.Password
import com.password4j.ScryptFunction
import com.password4j.types.Argon2
import com.password4j.types.Hmac
import org.penakelex.obscura.config.ServerConfig
import org.slf4j.LoggerFactory

class PasswordHasher(
    private val passwordConfig: ServerConfig.Security.Password,
) {
    private val logger = LoggerFactory.getLogger(PasswordHasher::class.java)

    private val hashingFunction: HashingFunction by lazy { createHashingFunction() }

    private fun createHashingFunction(): HashingFunction {
        val algorithm = passwordConfig.algorithm.uppercase().trim()
        val parameters = passwordConfig.hashParameters

        logger.info("Initializing PasswordHasher with algorithm: {}", algorithm)

        return when (algorithm) {
            "ARGON2ID", "ARGON2_ID" -> argon2(Argon2.ID)
            "ARGON2I", "ARGON2_I" -> argon2(Argon2.I)
            "ARGON2D", "ARGON2_D" -> argon2(Argon2.D)
            "BCRYPT" -> BcryptFunction.getInstance(parameters.logRounds)
            "SCRYPT" ->
                ScryptFunction.getInstance(
                    parameters.workFactor,
                    parameters.resources,
                    parameters.parallelism,
                    parameters.outputLength,
                )
            "PBKDF2" ->
                PBKDF2Function.getInstance(
                    Hmac.valueOf(parameters.hmacAlgorithm.uppercase().trim()),
                    parameters.iterations,
                    parameters.outputLength,
                )
            else ->
                throw IllegalArgumentException(
                    "Unsupported password hashing algorithm: $algorithm",
                )
        }
    }

    private fun argon2(type: Argon2): Argon2Function {
        val parameters = passwordConfig.hashParameters
        return Argon2Function.getInstance(
            parameters.memory,
            parameters.iterations,
            parameters.parallelism,
            parameters.outputLength,
            type,
        )
    }

    fun hash(password: String): String = Password.hash(password).with(hashingFunction).result

    fun verify(
        password: String,
        hash: String,
    ): Boolean =
        try {
            Password.check(password, hash).with(hashingFunction)
        } catch (e: Exception) {
            logger.warn(
                "Password verification failed due to hash issue: {}",
                e.message,
            )
            false
        }
}
