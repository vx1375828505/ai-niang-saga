package com.aitrainer.game.director

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Android Keystore-backed [CredentialStore] for the player-supplied
 * model API credential (design v2 sections 4-5).
 *
 * Storage shape: an AES-256-GCM key that never leaves the Android
 * Keystore encrypts each credential; only "Base64(iv).Base64(ciphertext)"
 * is written to an app-private (MODE_PRIVATE) SharedPreferences file.
 * Plaintext is never persisted, never logged (this file has no logging
 * at all), and the entry name is bound as GCM additional authenticated
 * data so entries cannot be swapped between keys.
 *
 * Assumed core interface (created in parallel; align on integration):
 * ```
 * interface CredentialStore {
 *     fun put(key: String, value: String)
 *     fun get(key: String): String?
 *     fun delete(key: String)
 * }
 * ```
 * If the landed interface is single-credential (put(value)/get()/
 * delete()), drop the `override` keywords from the keyed methods and
 * rename [putCredential]/[getCredential]/[deleteCredential] to match;
 * the storage logic is unchanged.
 */
class AndroidCredentialStore(context: Context) : CredentialStore {

    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Encrypts and stores [value] under [key], replacing any previous
     * entry. Throws IllegalArgumentException for a malformed key/value
     * and IllegalStateException when the ciphertext cannot be
     * persisted; the exception messages never contain the value.
     */
    override fun put(key: String, value: String) {
        requireValidKey(key)
        require(value.isNotBlank() && value.length <= MAX_VALUE_LENGTH) {
            "Credential value is empty or too long"
        }
        val plaintext = value.toByteArray(Charsets.UTF_8)
        try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            cipher.updateAAD(aad(key))
            val ciphertext = cipher.doFinal(plaintext)
            val stored = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) +
                "." + Base64.encodeToString(ciphertext, Base64.NO_WRAP)
            val committed = prefs.edit().putString(entryName(key), stored).commit()
            check(committed) { "Credential could not be persisted" }
        } finally {
            plaintext.fill(0)
        }
    }

    /**
     * Returns the decrypted credential, or null when absent, corrupted,
     * or undecryptable (e.g. the Keystore key was invalidated). A
     * corrupted entry is removed so the player is simply asked to
     * re-enter the credential instead of failing forever. Never throws
     * and never logs.
     */
    override fun get(key: String): String? {
        if (!isValidKey(key)) return null
        val stored = prefs.getString(entryName(key), null) ?: return null
        val plaintext = try {
            val parts = stored.split('.')
            require(parts.size == 2) { "Malformed stored credential" }
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            require(iv.size in 12..16 && ciphertext.isNotEmpty()) {
                "Malformed stored credential"
            }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                existingKey() ?: throw IllegalStateException("Credential key is gone"),
                GCMParameterSpec(GCM_TAG_BITS, iv),
            )
            cipher.updateAAD(aad(key))
            cipher.doFinal(ciphertext)
        } catch (e: Exception) {
            // Corrupt entry or invalidated key: drop it, report absent.
            prefs.edit().remove(entryName(key)).apply()
            return null
        }
        return try {
            String(plaintext, Charsets.UTF_8)
        } finally {
            plaintext.fill(0)
        }
    }

    /** Removes the entry for [key]. The Keystore key itself is kept. */
    override fun delete(key: String) {
        if (!isValidKey(key)) return
        prefs.edit().remove(entryName(key)).commit()
    }

    // Single-credential conveniences for the settings UI / ApiClient
    // wiring, so callers never hard-code the entry name.
    fun putCredential(value: String) = put(DEFAULT_KEY, value)

    fun getCredential(): String? = get(DEFAULT_KEY)

    fun deleteCredential() = delete(DEFAULT_KEY)

    /**
     * Full wipe: removes every stored credential and destroys the
     * Keystore key, so any ciphertext that survives elsewhere (e.g. an
     * old backup of the prefs file) becomes permanently undecryptable.
     */
    fun deleteAllAndDestroyKey() {
        prefs.edit().clear().commit()
        synchronized(KEY_LOCK) {
            try {
                val keyStore = loadKeyStore()
                if (keyStore.containsAlias(KEY_ALIAS)) {
                    keyStore.deleteEntry(KEY_ALIAS)
                }
            } catch (e: Exception) {
                // Entries are already gone; a stale key alone holds no
                // credential. Swallow rather than fail the wipe.
            }
        }
    }

    private fun getOrCreateKey(): SecretKey {
        synchronized(KEY_LOCK) {
            existingKeyLocked()?.let { return it }
            val generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                KEYSTORE_PROVIDER,
            )
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                // No user-authentication requirement: the director runs
                // unattended between battles. The key is still
                // non-exportable and app-bound by the Keystore.
                .build()
            generator.init(spec)
            return generator.generateKey()
        }
    }

    private fun existingKey(): SecretKey? = synchronized(KEY_LOCK) { existingKeyLocked() }

    private fun existingKeyLocked(): SecretKey? {
        val entry = try {
            loadKeyStore().getEntry(KEY_ALIAS, null)
        } catch (e: Exception) {
            null
        }
        return (entry as? KeyStore.SecretKeyEntry)?.secretKey
    }

    private fun loadKeyStore(): KeyStore =
        KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }

    private fun entryName(key: String): String = "$ENTRY_PREFIX$key"

    private fun aad(key: String): ByteArray =
        "$AAD_PREFIX$key".toByteArray(Charsets.UTF_8)

    private fun requireValidKey(key: String) {
        require(isValidKey(key)) { "Credential key has an invalid format" }
    }

    private fun isValidKey(key: String): Boolean =
        key.length in 1..64 && key.all { it.isLetterOrDigit() || it == '.' || it == '_' || it == '-' }

    companion object {
        /** Entry name for the single model API credential. */
        const val DEFAULT_KEY = "modelApiKey"

        // App-private prefs file; holds ciphertext only. When the
        // manifest/backup rules are next touched, exclude this file
        // from cloud backup and device transfer: the Keystore key does
        // not travel, so a restored copy is useless ciphertext anyway.
        private const val PREFS_NAME = "director_credentials"
        private const val ENTRY_PREFIX = "v1."
        private const val AAD_PREFIX = "ai-director-credential:v1:"
        private const val KEY_ALIAS = "ai-director-credential-key"
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val MAX_VALUE_LENGTH = 8192

        private val KEY_LOCK = Any()
    }
}
