package com.hamedsate.stfilemanager

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class AiProviderConfig(
    val baseUrl: String,
    val model: String,
    val apiKey: String
) {
    val isReady: Boolean
        get() = baseUrl.isNotBlank() && model.isNotBlank() && apiKey.isNotBlank()
}

/** Stores provider settings encrypted with an AES-256 key held by Android Keystore. */
object AssistantConfigStore {
    private const val PREFS_NAME = "st_ai_private_config"
    private const val VALUE_KEY = "encrypted_provider_config"
    private const val KEY_ALIAS = "st_ai_config_aes_v1"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val IV_LENGTH = 12

    fun load(context: Context): AiProviderConfig? = runCatching {
        val encoded = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(VALUE_KEY, null) ?: return null
        val packed = Base64.decode(encoded, Base64.NO_WRAP)
        require(packed.size > IV_LENGTH) { "Invalid encrypted settings" }
        val iv = packed.copyOfRange(0, IV_LENGTH)
        val ciphertext = packed.copyOfRange(IV_LENGTH, packed.size)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        val json = JSONObject(String(cipher.doFinal(ciphertext), Charsets.UTF_8))
        AiProviderConfig(
            baseUrl = json.optString("baseUrl"),
            model = json.optString("model"),
            apiKey = json.optString("apiKey")
        )
    }.getOrNull()

    fun save(context: Context, config: AiProviderConfig) {
        require(config.baseUrl.isNotBlank()) { "API base URL is required" }
        require(config.model.isNotBlank()) { "Model name is required" }
        require(config.apiKey.isNotBlank()) { "API key is required" }

        val json = JSONObject()
            .put("baseUrl", config.baseUrl.trim())
            .put("model", config.model.trim())
            .put("apiKey", config.apiKey)
            .toString()
            .toByteArray(Charsets.UTF_8)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val packed = cipher.iv + cipher.doFinal(json)
        val encoded = Base64.encodeToString(packed, Base64.NO_WRAP)
        check(
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString(VALUE_KEY, encoded).commit()
        ) { "Unable to save encrypted AI settings" }
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().remove(VALUE_KEY).apply()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }
}
