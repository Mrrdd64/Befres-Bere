package ir.RSL.BefresBere.core.integrationruntime

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import ir.RSL.BefresBere.core.integrationapi.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class IntegrationRuntime private constructor(context: Context) : IntegrationClient {
    private val preferences = context.applicationContext.getSharedPreferences("integration_connections", Context.MODE_PRIVATE)
    private val eventBus = MutableSharedFlow<IntegrationEvent>(extraBufferCapacity = 64)
    private val providers: Map<String, IntegrationProvider> = mapOf(CustomHttpProvider.ID to CustomHttpProvider())

    override fun connections(): List<IntegrationConnection> = synchronized(this) {
        runCatching { decryptConnections(preferences.getString(DATA_KEY, null)) }.getOrElse { emptyList() }
    }

    override fun saveConnection(connection: IntegrationConnection) {
        require(connection.id.isNotBlank() && connection.name.isNotBlank())
        require(connection.providerId == CustomHttpProvider.ID)
        require(connection.baseUrl.startsWith("https://", true)) { "Only HTTPS endpoints are allowed." }
        val updated = connections().filterNot { it.id == connection.id } + connection
        synchronized(this) { preferences.edit().putString(DATA_KEY, encryptConnections(updated)).apply() }
    }

    override fun deleteConnection(connectionId: String) {
        val updated = connections().filterNot { it.id == connectionId }
        synchronized(this) { preferences.edit().putString(DATA_KEY, encryptConnections(updated)).apply() }
    }

    override suspend fun execute(action: IntegrationAction): IntegrationActionResult {
        val connection = connections().firstOrNull { it.id == action.connectionId }
            ?: return IntegrationActionResult(false, error = "اتصال موردنظر پیدا نشد.")
        if (!connection.enabled) return IntegrationActionResult(false, error = "این اتصال غیرفعال است.")
        val provider = providers[connection.providerId]
            ?: return IntegrationActionResult(false, error = "Provider پشتیبانی نمی‌شود.")
        val result = runCatching { provider.execute(connection, action) }
            .getOrElse { IntegrationActionResult(false, error = it.message ?: "خطای نامشخص") }
        publishEvent(IntegrationEvent(
            id = UUID.randomUUID().toString(), connectionId = connection.id,
            providerId = connection.providerId,
            type = if (result.success) "action.succeeded" else "action.failed",
            payload = JSONObject().put("statusCode", result.statusCode ?: JSONObject.NULL)
                .put("error", result.error ?: JSONObject.NULL).toString(),
            occurredAtEpochMillis = System.currentTimeMillis()
        ))
        return result
    }

    override fun observeEvents(): Flow<IntegrationEvent> = eventBus
    override fun publishEvent(event: IntegrationEvent) { eventBus.tryEmit(event) }

    private fun encryptConnections(items: List<IntegrationConnection>): String {
        val json = JSONArray()
        items.forEach { c ->
            json.put(JSONObject().put("id", c.id).put("providerId", c.providerId)
                .put("name", c.name).put("baseUrl", c.baseUrl).put("method", c.method)
                .put("authType", c.authType.name).put("secret", c.secret)
                .put("apiKeyHeader", c.apiKeyHeader).put("headersJson", c.headersJson)
                .put("bodyTemplate", c.bodyTemplate).put("enabled", c.enabled))
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        return Base64.encodeToString(cipher.iv + cipher.doFinal(json.toString().toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }

    private fun decryptConnections(encoded: String?): List<IntegrationConnection> {
        if (encoded.isNullOrBlank()) return emptyList()
        val bytes = Base64.decode(encoded, Base64.NO_WRAP)
        require(bytes.size > IV_LENGTH)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, bytes.copyOfRange(0, IV_LENGTH)))
        val array = JSONArray(String(cipher.doFinal(bytes.copyOfRange(IV_LENGTH, bytes.size)), Charsets.UTF_8))
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            IntegrationConnection(
                id = o.getString("id"), providerId = o.getString("providerId"),
                name = o.getString("name"), baseUrl = o.getString("baseUrl"),
                method = o.optString("method", "GET"),
                authType = runCatching { IntegrationAuthType.valueOf(o.optString("authType", "NONE")) }
                    .getOrDefault(IntegrationAuthType.NONE),
                secret = o.optString("secret", ""), apiKeyHeader = o.optString("apiKeyHeader", "X-API-Key"),
                headersJson = o.optString("headersJson", "{}"), bodyTemplate = o.optString("bodyTemplate", "{}"),
                enabled = o.optBoolean("enabled", true))
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val store = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(KeyGenParameterSpec.Builder(KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }

    companion object {
        private const val DATA_KEY = "encrypted_connections_v1"
        private const val KEY_ALIAS = "befres_bere_integrations_v1"
        private const val ANDROID_KEY_STORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_LENGTH = 12
        @Volatile private var instance: IntegrationRuntime? = null
        fun get(context: Context): IntegrationRuntime = instance ?: synchronized(this) {
            instance ?: IntegrationRuntime(context).also { instance = it }
        }
    }
}

private class CustomHttpProvider : IntegrationProvider {
    override val id = ID
    override val capabilities = setOf(IntegrationCapability.OUTBOUND_ACTIONS, IntegrationCapability.MULTIPLE_CONNECTIONS)

    override suspend fun execute(connection: IntegrationConnection, action: IntegrationAction): IntegrationActionResult =
        withContext(Dispatchers.IO) {
            val url = URL(connection.baseUrl)
            require(url.protocol.equals("https", true)) { "فقط آدرس HTTPS مجاز است." }
            require(url.userInfo == null) { "اطلاعات ورود نباید داخل URL قرار بگیرد." }
            val method = (action.method ?: connection.method).uppercase()
            require(method in setOf("GET", "POST", "PUT", "DELETE")) { "متد HTTP پشتیبانی نمی‌شود." }
            val request = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 15000
                readTimeout = 20000
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            try {
                val headers = JSONObject(connection.headersJson.ifBlank { "{}" })
                headers.keys().forEach { key ->
                    require(key.isNotBlank() && !key.equals("Host", true) &&
                        !key.equals("Content-Length", true) && !key.equals("Connection", true)) {
                        "هدر غیرمجاز: " + key
                    }
                    request.setRequestProperty(key, headers.getString(key))
                }
                when (connection.authType) {
                    IntegrationAuthType.NONE -> Unit
                    IntegrationAuthType.BEARER -> {
                        require(connection.secret.isNotBlank())
                        request.setRequestProperty("Authorization", "Bearer " + connection.secret)
                    }
                    IntegrationAuthType.API_KEY -> {
                        require(connection.secret.isNotBlank() && connection.apiKeyHeader.isNotBlank())
                        request.setRequestProperty(connection.apiKeyHeader, connection.secret)
                    }
                }
                val body = action.body ?: connection.bodyTemplate
                if (method != "GET" && body.isNotBlank()) {
                    request.doOutput = true
                    request.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                }
                val code = request.responseCode
                val stream = if (code in 200..399) request.inputStream else request.errorStream
                val response = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                IntegrationActionResult(code in 200..299, code, response.take(12000),
                    if (code in 200..299) null else "پاسخ سرور: HTTP " + code)
            } finally { request.disconnect() }
        }

    companion object { const val ID = "custom.http" }
}
