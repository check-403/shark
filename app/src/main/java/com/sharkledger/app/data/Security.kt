package com.sharkledger.app.data

import android.content.Context
import java.security.MessageDigest

/** 安全锁配置。图案只保存哈希，不存明文序列。 */
object Security {

    private const val PREF = "security"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_BIOMETRIC = "biometric"
    private const val KEY_PATTERN = "pattern_hash"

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
        prefs(context).edit().putString(KEY_PATTERN, hash(sequence)).apply()
    }

    fun clearPattern(context: Context) {
        prefs(context).edit().remove(KEY_PATTERN).apply()
    }

    fun verifyPattern(context: Context, sequence: List<Int>): Boolean {
        val stored = prefs(context).getString(KEY_PATTERN, null) ?: return false
        return stored == hash(sequence)
    }

    private fun hash(sequence: List<Int>): String {
        val raw = sequence.joinToString("-")
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}
