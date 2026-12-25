package com.safetyshield.blocker.security

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Manages the optional 4–8 digit PIN lock using a per-device random salt and SHA-256 hash.
 * Never stores the PIN in plaintext.
 */
class PinManager(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _isPinEnabled = MutableStateFlow(hasPin())
    val isPinEnabled: StateFlow<Boolean> = _isPinEnabled.asStateFlow()

    fun hasPin(): Boolean = !prefs.getString(KEY_HASH, null).isNullOrBlank()

    fun setPin(pin: String): Boolean {
        val cleaned = pin.trim()
        if (cleaned.length < 4 || cleaned.length > 8 || !cleaned.all { it.isDigit() }) {
            return false
        }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }.toHex()
        val hash = sha256("$salt:$cleaned")
        prefs.edit()
            .putString(KEY_SALT, salt)
            .putString(KEY_HASH, hash)
            .apply()
        _isPinEnabled.value = true
        return true
    }

    fun verifyPin(pin: String): Boolean {
        val salt = prefs.getString(KEY_SALT, null) ?: return true
        val savedHash = prefs.getString(KEY_HASH, null) ?: return true
        val candidateHash = sha256("$salt:${pin.trim()}")
        return constantTimeEquals(savedHash, candidateHash)
    }

    fun clearPin() {
        prefs.edit().remove(KEY_SALT).remove(KEY_HASH).apply()
        _isPinEnabled.value = false
    }

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.toHex()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) {
            diff = diff or (a[i].code xor b[i].code)
        }
        return diff == 0
    }

    companion object {
        private const val PREFS_NAME = "safety_shield_security"
        private const val KEY_SALT = "pin_salt"
        private const val KEY_HASH = "pin_hash"
    }
}
