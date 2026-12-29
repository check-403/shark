package com.sharkledger.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** 安全锁配置。图案与 PIN 使用随机盐 PBKDF2-HMAC-SHA256 哈希存储，并支持错误次数冷却。 */
object Security {

    private const val PREF = "security"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_BIOMETRIC = "biometric"
    private const val KEY_PATTERN = "pattern_hash"
    private const val KEY_PIN = "pin_hash"
    private const val KEY_PIN_LEN = "pin_len"
    private const val KEY_FAIL_COUNT = "fail_count"
    private const val KEY_LOCK_UNTIL = "lock_until"

    private const val PBKDF2_PREFIX = "pbkdf2"
    private const val PBKDF2_ITERATIONS = 120_000
    private const val PBKDF2_KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val MAX_LOCK_MILLIS = 300_000L

    /** 对外暴露当前安全锁是否实际生效，供 MainActivity 实时更新 FLAG_SECURE。 */
    val enabledFlow = MutableStateFlow(false)

    @Volatile
    private var suppressNextStop = false

    fun suppressNextLock() {
        suppressNextStop = true
    }

    fun consumeSuppressNextLock(): Boolean {
        val v = suppressNextStop
        suppressNextStop = false
        return v
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean {
        val on = prefs(context).getBoolean(KEY_ENABLED, false)
        enabledFlow.value = on && (hasPin(context) || hasPattern(context))
        return on
    }

    fun isEffectivelyEnabled(context: Context): Boolean {
        val on = isEnabled(context) && (hasPin(context) || hasPattern(context))
        enabledFlow.value = on
        return on
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
        enabledFlow.value = enabled && (hasPin(context) || hasPattern(context))
    }

    fun isBiometric(context: Context): Boolean = prefs(context).getBoolean(KEY_BIOMETRIC, false)

    fun setBiometric(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_BIOMETRIC, enabled).apply()
    }

    fun hasPattern(context: Context): Boolean = prefs(context).getString(KEY_PATTERN, null) != null

    fun setPattern(context: Context, sequence: List<Int>) {
        val raw = sequence.joinToString("-")
        prefs(context).edit().putString(KEY_PATTERN, hashPbkdf2(raw)).apply()
        resetFailures(context)
        enabledFlow.value = isEnabled(context)
    }

    fun clearPattern(context: Context) {
        prefs(context).edit().remove(KEY_PATTERN).apply()
        enabledFlow.value = isEnabled(context)
    }

    fun verifyPattern(context: Context, sequence: List<Int>): Boolean {
        val stored = prefs(context).getString(KEY_PATTERN, null) ?: return false
        val raw = sequence.joinToString("-")
        val ok = verifyStoredHash(raw, stored)
        if (ok && !stored.startsWith("$PBKDF2_PREFIX:")) {
            prefs(context).edit().putString(KEY_PATTERN, hashPbkdf2(raw)).apply()
        }
        return ok
    }

    fun hasPin(context: Context): Boolean = prefs(context).getString(KEY_PIN, null) != null

    /** PIN 的位数（4~6），解锁页按它决定输入几位后自动校验。 */
    fun pinLength(context: Context): Int = prefs(context).getInt(KEY_PIN_LEN, 6)

    fun setPin(context: Context, code: String) {
        prefs(context).edit()
            .putString(KEY_PIN, hashPbkdf2(code))
            .putInt(KEY_PIN_LEN, code.length)
            .apply()
        resetFailures(context)
        enabledFlow.value = isEnabled(context)
    }

    fun clearPin(context: Context) {
        prefs(context).edit().remove(KEY_PIN).remove(KEY_PIN_LEN).apply()
        enabledFlow.value = isEnabled(context)
    }

    fun verifyPin(context: Context, code: String): Boolean {
        val stored = prefs(context).getString(KEY_PIN, null) ?: return false
        val ok = verifyStoredHash(code, stored)
        if (ok && !stored.startsWith("$PBKDF2_PREFIX:")) {
            prefs(context).edit().putString(KEY_PIN, hashPbkdf2(code)).apply()
        }
        return ok
    }

    fun failCount(context: Context): Int = prefs(context).getInt(KEY_FAIL_COUNT, 0)

    fun remainingLockMillis(context: Context, now: Long = System.currentTimeMillis()): Long {
        val p = prefs(context)
        val lockUntil = p.getLong(KEY_LOCK_UNTIL, 0L)
        if (lockUntil <= now) return 0L
        val remaining = lockUntil - now
        // 防止系统时间被大幅回拨导致永久锁死
        if (remaining > MAX_LOCK_MILLIS) {
            p.edit().putLong(KEY_LOCK_UNTIL, now + MAX_LOCK_MILLIS).apply()
            return MAX_LOCK_MILLIS
        }
        return remaining
    }

    /** 记录一次校验失败，返回 (累计失败次数, 本次冷却毫秒数)。 */
    fun recordFailure(context: Context, now: Long = System.currentTimeMillis()): Pair<Int, Long> {
        val p = prefs(context)
        val fails = p.getInt(KEY_FAIL_COUNT, 0) + 1
        val cooldown = when {
            fails < 5 -> 0L
            fails == 5 -> 30_000L
            fails <= 7 -> 60_000L
            else -> MAX_LOCK_MILLIS
        }
        val edit = p.edit().putInt(KEY_FAIL_COUNT, fails)
        if (cooldown > 0L) edit.putLong(KEY_LOCK_UNTIL, now + cooldown)
        edit.apply()
        return fails to cooldown
    }

    fun resetFailures(context: Context) {
        prefs(context).edit().remove(KEY_FAIL_COUNT).remove(KEY_LOCK_UNTIL).apply()
    }

    internal fun hashPbkdf2(
        raw: String,
        salt: ByteArray = randomSalt(),
        iterations: Int = PBKDF2_ITERATIONS
    ): String {
        val spec = PBEKeySpec(raw.toCharArray(), salt, iterations, PBKDF2_KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val derived = factory.generateSecret(spec).encoded
        spec.clearPassword()
        val enc = Base64.getEncoder()
        return "$PBKDF2_PREFIX:$iterations:${enc.encodeToString(salt)}:${enc.encodeToString(derived)}"
    }

    internal fun legacySha256(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    internal fun verifyStoredHash(raw: String, stored: String): Boolean {
        if (stored.startsWith("$PBKDF2_PREFIX:")) {
            val parts = stored.split(':')
            if (parts.size != 4) return false
            val iterations = parts[1].toIntOrNull()?.takeIf { it > 0 } ?: return false
            val dec = Base64.getDecoder()
            val salt = runCatching { dec.decode(parts[2]) }.getOrNull() ?: return false
            val expected = runCatching { dec.decode(parts[3]) }.getOrNull() ?: return false
            val spec = PBEKeySpec(raw.toCharArray(), salt, iterations, expected.size * 8)
            val actual = runCatching {
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            }.getOrNull() ?: return false
            spec.clearPassword()
            return MessageDigest.isEqual(actual, expected)
        }
        val actual = legacySha256(raw).toByteArray(Charsets.UTF_8)
        val expected = stored.toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(actual, expected)
    }

    private fun randomSalt(): ByteArray = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
}
