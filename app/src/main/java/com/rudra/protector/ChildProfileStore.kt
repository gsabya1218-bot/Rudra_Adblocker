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
    private const val PIN_HASH = "parent_pin_hash"\n    private const val RECOVERY_SALT = "parent_recovery_salt"\n    private const val RECOVERY_HASH = "parent_recovery_hash"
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
        if (pin.size < 6 || pin.any { !it.isDigit() }) return false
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
            pin.fill('\\u0000')
            return null
        }
        val code = newRecoveryCode()
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        if (!setParentPin(context, pin)) return null
        val hash = derive(code.toCharArray(), salt)
        prefs(context).edit()
            .putString(RECOVERY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(RECOVERY_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
            .apply()
        return code
    }

    fun resetParentPinWithRecovery(context: Context, recoveryCode: CharArray, newPin: CharArray): String? {
        try {
            if (newPin.size < 6 || newPin.any { !it.isDigit() }) return null
            val p = prefs(context)
            val saltText = p.getString(RECOVERY_SALT, null) ?: return null
            val hashText = p.getString(RECOVERY_HASH, null) ?: return null
            val salt = Base64.decode(saltText, Base64.NO_WRAP)
            val expected = Base64.decode(hashText, Base64.NO_WRAP)
            val actual = derive(recoveryCode, salt)
            if (!MessageDigest.isEqual(expected, actual)) return null
            val newCode = newRecoveryCode()
            val newSalt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            if (!setParentPin(context, newPin)) return null
            val newHash = derive(newCode.toCharArray(), newSalt)
            p.edit()
                .putString(RECOVERY_SALT, Base64.encodeToString(newSalt, Base64.NO_WRAP))
                .putString(RECOVERY_HASH, Base64.encodeToString(newHash, Base64.NO_WRAP))
                .apply()
            return newCode
        } catch (_: Exception) {
            return null
        } finally {
            recoveryCode.fill('\\u0000')
            newPin.fill('\\u0000')
        }
    }

    private fun newRecoveryCode(): String {
        val random = SecureRandom()
        return buildString { repeat(12) { append(random.nextInt(10)) } }
    }

    fun verifyParentPin(context: Context, pin: CharArray): Boolean {
        return try {
            val p = prefs(context)
            val salt = Base64.decode(p.getString(PIN_SALT, "") ?: "", Base64.NO_WRAP)
            val expected = Base64.decode(p.getString(PIN_HASH, "") ?: "", Base64.NO_WRAP)
            MessageDigest.isEqual(expected, derive(pin, salt))
        } catch (_: Exception) {
            false
        } finally {
            pin.fill('\u0000')
        }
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
