package ir.RSL.BefresBere.core.airuntime

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import ir.RSL.BefresBere.core.aiapi.AiModel
import ir.RSL.BefresBere.core.aiapi.AiProtocol
import ir.RSL.BefresBere.core.aiapi.AiProvider
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Stores provider registry and credentials as one AES-GCM encrypted payload. */
class AiProfileStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("befresbere_ai_profiles", Context.MODE_PRIVATE)

    fun save(providers: List<AiProvider>) {
        val array = JSONArray()
        providers.forEach { provider ->
            array.put(JSONObject().apply {
                put("id", provider.id); put("name", provider.name); put("baseUrl", provider.baseUrl)
                put("apiKey", provider.apiKey); put("selectedModelId", provider.selectedModelId ?: JSONObject.NULL)
                put("protocol", provider.protocol.name)
                put("models", JSONArray().apply {
                    provider.models.forEach { model ->
                        put(JSONObject().put("id", model.id).put("name", model.name).put("modelId", model.modelId)
                            .put("supportsVision", model.supportsVision).put("supportsTools", model.supportsTools)
                            .put("contextWindow", model.contextWindow ?: JSONObject.NULL))
                    }
                })
            })
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(array.toString().toByteArray(Charsets.UTF_8))
        prefs.edit().putString(IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString(DATA, Base64.encodeToString(encrypted, Base64.NO_WRAP)).apply()
    }

    fun load(): List<AiProvider> {
        val iv = prefs.getString(IV, null) ?: return emptyList()
        val data = prefs.getString(DATA, null) ?: return emptyList()
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
            val array = JSONArray(String(cipher.doFinal(Base64.decode(data, Base64.NO_WRAP)), Charsets.UTF_8))
            (0 until array.length()).map { i ->
                val item = array.getJSONObject(i)
                val modelsJson = item.optJSONArray("models") ?: JSONArray()
                val models = (0 until modelsJson.length()).map { j ->
                    val model = modelsJson.getJSONObject(j)
                    AiModel(
                        model.getString("id"), model.getString("name"), model.getString("modelId"),
                        model.optBoolean("supportsVision", false), model.optBoolean("supportsTools", false),
                        model.optInt("contextWindow", 0).takeIf { it > 0 }
                    )
                }
                val protocol = runCatching { AiProtocol.valueOf(item.optString("protocol")) }
                    .getOrDefault(AiProtocol.OPENAI_CHAT_COMPLETIONS)
                AiProvider(item.getString("id"), item.getString("name"), item.getString("baseUrl"),
                    item.optString("apiKey"), models,
                    item.optString("selectedModelId").takeIf { it.isNotBlank() && it != "null" }, protocol)
            }
        }.getOrDefault(emptyList())
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance("AES", "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }
    private companion object {
        const val ALIAS = "befresbere.ai.profiles.v1"
        const val IV = "profiles_iv"
        const val DATA = "profiles_ciphertext"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
