package com.rudra.protector

import android.content.Context
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class ChildProfile(
    val id: String,
    val name: String,
    val approvedPackages: Set<String>
)

/** Local-only family profile store. No child profile data is uploaded. */
object ChildProfileStore {
    private const val PREFS = "rudra_child_mode"
    private const val PROFILES = "profiles"
    private const val PIN_SALT = "parent_pin_salt"
    private const val PIN_HASH = "parent_pin_hash"
    private const val RECOVERY_SALT = "parent_recovery_salt"
    private const val RECOVERY_HASH = "parent_recovery_hash"
    private const val AUTH_FAILURES = "parent_auth_failures"
    private const val AUTH_LOCK_UNTIL = "parent_auth_lock_until"
    private const val PIN_ITERATIONS = 120_000
    private const val PIN_BITS = 256

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun profiles(context: Context): List<ChildProfile> {
        val raw = prefs(context).getString(PROFILES, "[]") ?: "[]"
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val packages = item.optJSONArray("approvedPackages") ?: JSONArray()
                ChildProfile(
                    item.optString("id"),
                    item.optString("name"),
                    (0 until packages.length()).map { packages.optString(it) }.filter { it.isNotBlank() }.toSet()
                )
            }.filter { it.id.isNotBlank() && it.name.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun create(context: Context, name: String): ChildProfile {
        val profile = ChildProfile(UUID.randomUUID().toString(), name.trim(), emptySet())
        save(context, profiles(context) + profile)
        return profile
    }

    fun updateApprovedApps(context: Context, id: String, packages: Set<String>) {
        save(context, profiles(context).map {
            if (it.id == id) it.copy(approvedPackages = packages) else it
        })
    }

    fun delete(context: Context, id: String) {
        save(context, profiles(context).filterNot { it.id == id })
    }

    private fun save(context: Context, profiles: List<ChildProfile>) {
        val array = JSONArray()
        profiles.forEach { profile ->
            val approved = JSONArray()
            profile.approvedPackages.sorted().forEach { approved.put(it) }
            array.put(JSONObject().put("id", profile.id).put("name", profile.name)
                .put("approvedPackages", approved))
        }
        prefs(context).edit().putString(PROFILES, array.toString()).apply()
    }

    fun hasParentPin(context: Context): Boolean =
        prefs(context).contains(PIN_SALT) && prefs(context).contains(PIN_HASH)

    fun setParentPin(context: Context, pin: CharArray): Boolean {
        if (pin.size < 6 || pin.any { !it.isDigit() }) {
            pin.fill('\u0000')
            return false
        }
        return try {
            val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val hash = derive(pin, salt)
            prefs(context).edit()
                .putString(PIN_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString(PIN_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
                .apply()
            true
        } catch (_: Exception) {
            false
        } finally {
            pin.fill('\u0000')
        }
    }

    fun setParentPinAndCreateRecovery(context: Context, pin: CharArray): String? {
        if (pin.size < 6 || pin.any { !it.isDigit() }) {
            pin.fill('\u0000')
            return null
        }
        return try {
            val pinSalt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val pinHash = derive(pin, pinSalt)
            val code = newRecoveryCode()
            val recoverySalt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val recoveryHash = derive(code.toCharArray(), recoverySalt)
            prefs(context).edit()
                .putString(PIN_SALT, Base64.encodeToString(pinSalt, Base64.NO_WRAP))
                .putString(PIN_HASH, Base64.encodeToString(pinHash, Base64.NO_WRAP))
                .putString(RECOVERY_SALT, Base64.encodeToString(recoverySalt, Base64.NO_WRAP))
                .putString(RECOVERY_HASH, Base64.encodeToString(recoveryHash, Base64.NO_WRAP))
                .remove(AUTH_FAILURES)
                .remove(AUTH_LOCK_UNTIL)
                .apply()
            code
        } catch (_: Exception) {
            null
        } finally {
            pin.fill('\u0000')
        }
    }

    fun resetParentPinWithRecovery(context: Context, recoveryCode: CharArray, newPin: CharArray): String? {
        try {
            if (newPin.size < 6 || newPin.any { !it.isDigit() } ||
                recoveryCode.size != 12 || recoveryCode.any { !it.isDigit() }) return null
            val p = prefs(context)
            if (p.getLong(AUTH_LOCK_UNTIL, 0L) > System.currentTimeMillis()) return null
            val saltText = p.getString(RECOVERY_SALT, null) ?: return null
            val hashText = p.getString(RECOVERY_HASH, null) ?: return null
            val salt = Base64.decode(saltText, Base64.NO_WRAP)
            val expected = Base64.decode(hashText, Base64.NO_WRAP)
            val actual = derive(recoveryCode, salt)
            if (!MessageDigest.isEqual(expected, actual)) {
                recordAuthFailure(p)
                return null
            }
            val newCode = newRecoveryCode()
            val newPinSalt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val newPinHash = derive(newPin, newPinSalt)
            val newRecoverySalt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val newRecoveryHash = derive(newCode.toCharArray(), newRecoverySalt)
            p.edit()
                .putString(PIN_SALT, Base64.encodeToString(newPinSalt, Base64.NO_WRAP))
                .putString(PIN_HASH, Base64.encodeToString(newPinHash, Base64.NO_WRAP))
                .putString(RECOVERY_SALT, Base64.encodeToString(newRecoverySalt, Base64.NO_WRAP))
                .putString(RECOVERY_HASH, Base64.encodeToString(newRecoveryHash, Base64.NO_WRAP))
                .remove(AUTH_FAILURES)
                .remove(AUTH_LOCK_UNTIL)
                .apply()
            return newCode
        } catch (_: Exception) {
            return null
        } finally {
            recoveryCode.fill('\u0000')
            newPin.fill('\u0000')
        }
    }

    private fun newRecoveryCode(): String {
        val random = SecureRandom()
        return buildString { repeat(12) { append(random.nextInt(10)) } }
    }

    fun verifyParentPin(context: Context, pin: CharArray): Boolean {
        val p = prefs(context)
        return try {
            if (p.getLong(AUTH_LOCK_UNTIL, 0L) > System.currentTimeMillis()) return false
            val salt = Base64.decode(p.getString(PIN_SALT, "") ?: "", Base64.NO_WRAP)
            val expected = Base64.decode(p.getString(PIN_HASH, "") ?: "", Base64.NO_WRAP)
            val valid = MessageDigest.isEqual(expected, derive(pin, salt))
            if (valid) {
                p.edit().remove(AUTH_FAILURES).remove(AUTH_LOCK_UNTIL).apply()
            } else {
                recordAuthFailure(p)
            }
            valid
        } catch (_: Exception) {
            false
        } finally {
            pin.fill('\u0000')
        }
    }

    private fun recordAuthFailure(p: android.content.SharedPreferences) {
        val attempts = p.getInt(AUTH_FAILURES, 0) + 1
        val lockMillis = when {
            attempts >= 15 -> 30 * 60_000L
            attempts >= 10 -> 5 * 60_000L
            attempts >= 5 -> 30_000L
            else -> 0L
        }
        val editor = p.edit().putInt(AUTH_FAILURES, attempts)
        if (lockMillis > 0) editor.putLong(AUTH_LOCK_UNTIL, System.currentTimeMillis() + lockMillis)
        editor.apply()
    }

    private fun derive(pin: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin, salt, PIN_ITERATIONS, PIN_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
