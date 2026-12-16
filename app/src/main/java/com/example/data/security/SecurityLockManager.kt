package com.example.data.security

import android.content.Context
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom

private val Context.securityDataStore: DataStore<Preferences> by preferencesDataStore(name = "paisa_security_prefs")

data class SecurityLockState(
    val pinEnabled: Boolean = false,
    val biometricEnabled: Boolean = false
)

class SecurityLockManager(private val context: Context) {
    private val keyPinHash = stringPreferencesKey("pin_hash")
    private val keyPinSalt = stringPreferencesKey("pin_salt")
    private val keyBioEnabled = booleanPreferencesKey("biometric_enabled")

    val lockState: Flow<SecurityLockState> = context.securityDataStore.data.map { prefs ->
        SecurityLockState(
            pinEnabled = !prefs[keyPinHash].isNullOrBlank(),
            biometricEnabled = prefs[keyBioEnabled] ?: false
        )
    }

    suspend fun isPinEnabled(): Boolean {
        return !context.securityDataStore.data.first()[keyPinHash].isNullOrBlank()
    }

    suspend fun isBiometricEnabled(): Boolean {
        return context.securityDataStore.data.first()[keyBioEnabled] ?: false
    }

    fun canUseBiometrics(): Boolean {
        val manager = BiometricManager.from(context)
        val result = manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
        )
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    suspend fun setPin(pin: String) {
        val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val salt = Base64.encodeToString(saltBytes, Base64.NO_WRAP)
        val hash = sha256("$salt:$pin")
        context.securityDataStore.edit { prefs ->
            prefs[keyPinSalt] = salt
            prefs[keyPinHash] = hash
        }
    }

    suspend fun verifyPin(pin: String): Boolean {
        val prefs = context.securityDataStore.data.first()
        val salt = prefs[keyPinSalt] ?: return false
        val expectedHash = prefs[keyPinHash] ?: return false
        return sha256("$salt:$pin") == expectedHash
    }

    suspend fun disablePin() {
        context.securityDataStore.edit { prefs ->
            prefs.remove(keyPinHash)
            prefs.remove(keyPinSalt)
            prefs[keyBioEnabled] = false
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.securityDataStore.edit { prefs ->
            prefs[keyBioEnabled] = enabled
        }
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
