package com.calllog.app.data

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Keeps a salted, slow hash of the password. The password itself is never stored. */
class PasswordStore(context: Context) {
    private val prefs = context.getSharedPreferences("lock", Context.MODE_PRIVATE)

    val isSet get() = prefs.contains(HASH)

    /** Returns false if the phone couldn't save it. */
    fun set(password: String): Boolean {
        val salt = ByteArray(16).also(SecureRandom()::nextBytes)
        return prefs.edit()
            .putString(SALT, encode(salt))
            .putInt(ITERATIONS, DEFAULT_ITERATIONS)
            .putString(HASH, encode(hash(password, salt, DEFAULT_ITERATIONS)))
            .commit()
    }

    fun matches(password: String): Boolean {
        val salt = prefs.getString(SALT, null) ?: return false
        val expected = prefs.getString(HASH, null) ?: return false
        val actual = hash(password, decode(salt), prefs.getInt(ITERATIONS, DEFAULT_ITERATIONS))
        return MessageDigest.isEqual(decode(expected), actual)
    }

    private fun hash(password: String, salt: ByteArray, iterations: Int): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(password.toCharArray(), salt, iterations, 256)).encoded

    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun decode(text: String) = Base64.decode(text, Base64.NO_WRAP)

    companion object {
        const val MIN_LENGTH = 6
        private const val DEFAULT_ITERATIONS = 210_000
        private const val SALT = "salt"
        private const val HASH = "hash"
        private const val ITERATIONS = "iterations"
    }
}
