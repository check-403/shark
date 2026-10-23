package com.sharkledger.app.data

import android.content.Context
import java.security.MessageDigest

/** 安全锁配置。图案与 PIN 只保存哈希，不存明文。 */
object Security {

    private const val PREF = "security"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_BIOMETRIC = "biometric"
    private const val KEY_PATTERN = "pattern_hash"
    private const val KEY_PIN = "pin_hash"
    private const val KEY_PIN_LEN = "pin_len"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun isBiometric(context: Context): Boolean = prefs(context).getBoolean(KEY_BIOMETRIC, false)

    fun setBiometric(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_BIOMETRIC, enabled).apply()
    }

    fun hasPattern(context: Context): Boolean = prefs(context).getString(KEY_PATTERN, null) != null

    fun setPattern(context: Context, sequence: List<Int>) {
        prefs(context).edit().putString(KEY_PATTERN, hash(sequence.joinToString("-"))).apply()
    }

    fun clearPattern(context: Context) {
        prefs(context).edit().remove(KEY_PATTERN).apply()
    }

    fun verifyPattern(context: Context, sequence: List<Int>): Boolean {
        val stored = prefs(context).getString(KEY_PATTERN, null) ?: return false
        return stored == hash(sequence.joinToString("-"))
    }

    fun hasPin(context: Context): Boolean = prefs(context).getString(KEY_PIN, null) != null

    /** PIN 的位数（4~6），解锁页按它决定输入几位后自动校验。 */
    fun pinLength(context: Context): Int = prefs(context).getInt(KEY_PIN_LEN, 6)

    fun setPin(context: Context, code: String) {
        prefs(context).edit()
            .putString(KEY_PIN, hash(code))
            .putInt(KEY_PIN_LEN, code.length)
            .apply()
    }

    fun clearPin(context: Context) {
        prefs(context).edit().remove(KEY_PIN).remove(KEY_PIN_LEN).apply()
    }

    fun verifyPin(context: Context, code: String): Boolean {
        val stored = prefs(context).getString(KEY_PIN, null) ?: return false
        return stored == hash(code)
    }

    private fun hash(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}
