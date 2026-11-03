package com.myai.uvs.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * API Key 的落地方式：AndroidKeyStore 里的 AES-256-GCM 密钥加密后存 SharedPreferences。
 * 与 EncryptedSharedPreferences 同一套底层机制（Keystore 托管密钥 + 密文落盘），
 * 但不引入已废弃的 androidx.security 依赖；Key 不进 APK、不进日志。
 */
class SecureKeyStore(context: Context) {

    private val prefs = context.getSharedPreferences("uvs_secure", Context.MODE_PRIVATE)

    private val alias = "uvs_api_key_v1"

    private fun secretKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    fun save(apiKey: String) {
        val plain = apiKey.trim()
        if (plain.isEmpty()) {
            clear()
            return
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val payload = ByteArray(iv.size + encrypted.size)
        iv.copyInto(payload, 0)
        encrypted.copyInto(payload, iv.size)
        prefs.edit().putString("payload", Base64.encodeToString(payload, Base64.NO_WRAP)).apply()
    }

    fun load(): String? {
        val stored = prefs.getString("payload", null) ?: return null
        return runCatching {
            val payload = Base64.decode(stored, Base64.NO_WRAP)
            val iv = payload.copyOfRange(0, 12)
            val body = payload.copyOfRange(12, payload.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(body), Charsets.UTF_8)
        }.getOrNull()
    }

    fun hasKey(): Boolean = !load().isNullOrBlank()

    fun masked(): String {
        val k = load() ?: return ""
        if (k.length <= 10) return "••••••"
        return k.take(6) + "…" + k.takeLast(4)
    }

    fun clear() {
        prefs.edit().remove("payload").apply()
        runCatching {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(alias)
        }
    }
}

data class AppSettings(
    val model: String = DeepSeekClient.DEFAULT_MODEL,
    val defaultDurationSec: Int = 5,
    val defaultAspectRatio: String = "9:16",
    val defaultPlatform: String = "muse",
    val includeTimeline: Boolean = true,
)

private val Context.settingsDataStore by preferencesDataStore(name = "uvs_settings")

class SettingsStore(private val context: Context) {

    private object Keys {
        val model = stringPreferencesKey("model")
        val duration = intPreferencesKey("default_duration")
        val aspect = stringPreferencesKey("default_aspect")
        val platform = stringPreferencesKey("default_platform")
        val includeTimeline = booleanPreferencesKey("include_timeline")
    }

    val flow: Flow<AppSettings> = context.settingsDataStore.data.map { p ->
        AppSettings(
            model = p[Keys.model] ?: DeepSeekClient.DEFAULT_MODEL,
            defaultDurationSec = p[Keys.duration] ?: 5,
            defaultAspectRatio = p[Keys.aspect] ?: "9:16",
            defaultPlatform = p[Keys.platform] ?: "muse",
            includeTimeline = p[Keys.includeTimeline] ?: true,
        )
    }

    suspend fun current(): AppSettings = flow.first()

    suspend fun setModel(model: String) = context.settingsDataStore.edit { it[Keys.model] = model }

    suspend fun setDefaultDuration(sec: Int) = context.settingsDataStore.edit { it[Keys.duration] = sec }

    suspend fun setDefaultAspect(aspect: String) = context.settingsDataStore.edit { it[Keys.aspect] = aspect }

    suspend fun setDefaultPlatform(platform: String) = context.settingsDataStore.edit { it[Keys.platform] = platform }

    suspend fun setIncludeTimeline(include: Boolean) = context.settingsDataStore.edit { it[Keys.includeTimeline] = include }
}
