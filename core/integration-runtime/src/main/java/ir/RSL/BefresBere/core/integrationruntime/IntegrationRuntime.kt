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
import jakarta.mail.Flags
import jakarta.mail.Folder
import jakarta.mail.Message
import jakarta.mail.Part
import jakarta.mail.Session
import jakarta.mail.Store
import jakarta.mail.Transport
import jakarta.mail.UIDFolder
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeMessage
import jakarta.mail.Multipart
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.security.MessageDigest
import java.util.Properties
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class IntegrationRuntime private constructor(context: Context) : IntegrationClient {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences("integration_connections", Context.MODE_PRIVATE)
    private val eventBus = MutableSharedFlow<IntegrationEvent>(extraBufferCapacity = 64)
    init { TelegramPollingWorker.schedule(appContext) }

    private val providers: Map<String, IntegrationProvider> = mapOf(
        CustomHttpProvider.ID to CustomHttpProvider(),
        "website.rest" to WebsiteRestProvider(preferences),
        TelegramBotProvider.ID to TelegramBotProvider(preferences),
        "bale.bot" to TelegramBotProvider(preferences, "bale.bot", "https://tapi.bale.ai/bot"),
        "whatsapp.cloud" to MetaMessagingProvider("whatsapp.cloud", isWhatsApp = true),
        "instagram.graph" to MetaMessagingProvider("instagram.graph", isWhatsApp = false),
        "email.smtp" to EmailProvider(preferences),
        "sms.gateway" to CustomHttpProvider()
    )

    override fun connections(): List<IntegrationConnection> = synchronized(this) {
        runCatching { decryptConnections(preferences.getString(DATA_KEY, null)) }.getOrElse { emptyList() }
    }

    override fun saveConnection(connection: IntegrationConnection) {
        require(connection.id.isNotBlank() && connection.name.isNotBlank())
        require(IntegrationProviderCatalog.find(connection.providerId) != null) { "Provider ناشناخته است." }
        when (connection.providerId) {
            CustomHttpProvider.ID, "website.rest", "sms.gateway" ->
                require(connection.baseUrl.startsWith("https://", true)) { "فقط آدرس HTTPS مجاز است." }
            TelegramBotProvider.ID, "bale.bot" -> {
                require(connection.secret.isNotBlank()) { "توکن ربات تلگرام الزامی است." }
                require(connection.baseUrl.isNotBlank()) { "شناسه چت یا مقصد الزامی است." }
            }
            "email.smtp" -> {
                require(connection.baseUrl.isNotBlank()) { "SMTP Host الزامی است." }
                require(connection.secret.isNotBlank()) { "App Password الزامی است." }
                val config = JSONObject(connection.configJson)
                require(config.optString("username").contains("@")) { "نام کاربری باید نشانی ایمیل کامل باشد." }
                require(config.optInt("smtpPort", 587) in setOf(465, 587)) { "SMTP Port باید 465 یا 587 باشد." }
                require(config.optString("imapHost").isNotBlank()) { "IMAP Host الزامی است." }
                require(config.optInt("imapPort", 993) == 993) { "در این نسخه IMAP امن روی پورت 993 پشتیبانی می‌شود." }
            }
            "whatsapp.cloud", "instagram.graph" -> {
                require(connection.secret.isNotBlank()) { "توکن دسترسی Meta الزامی است." }
                require(connection.baseUrl.matches(Regex("[0-9]+"))) { "شناسه حساب یا Phone Number ID باید عددی باشد." }
                val version = runCatching { JSONObject(connection.configJson).optString("apiVersion", "v27.0") }.getOrDefault("v27.0")
                require(version.matches(Regex("v[0-9]+\\.[0-9]+"))) { "نسخه Graph API باید مانند v27.0 باشد." }
            }
        }
        val updated = connections().filterNot { it.id == connection.id } + connection
        synchronized(this) { preferences.edit().putString(DATA_KEY, encryptConnections(updated)).apply() }
    }

    override fun deleteConnection(connectionId: String) {
        val updated = connections().filterNot { it.id == connectionId }
        synchronized(this) {
            preferences.edit().putString(DATA_KEY, encryptConnections(updated))
                .remove("telegram_offset_$connectionId")
                .remove("bot_offset_telegram.bot_$connectionId")
                .remove("bot_offset_bale.bot_$connectionId").apply()
        }
    }

    override suspend fun execute(action: IntegrationAction): IntegrationActionResult {
        val connection = connections().firstOrNull { it.id == action.connectionId }
            ?: return IntegrationActionResult(false, error = "اتصال موردنظر پیدا نشد.")
        if (!connection.enabled) return IntegrationActionResult(false, error = "این اتصال غیرفعال است.")
        val provider = providers[connection.providerId]
            ?: return IntegrationActionResult(false, error = "این Provider هنوز adapter اجرایی ندارد.")
        val result = runCatching { provider.execute(connection, action) }
            .getOrElse { IntegrationActionResult(false, error = it.message ?: "خطای نامشخص") }
        runCatching {
            publishEvent(IntegrationEvent(
                id = UUID.randomUUID().toString(), connectionId = connection.id,
                providerId = connection.providerId,
                type = if (result.success) "action.succeeded" else "action.failed",
                payload = JSONObject().put("statusCode", result.statusCode ?: JSONObject.NULL)
                    .put("error", result.error ?: JSONObject.NULL).toString(),
                occurredAtEpochMillis = System.currentTimeMillis()
            ))
        }
        return result
    }

    override suspend fun pollIncomingEvents(connectionId: String): IntegrationActionResult {
        val connection = connections().firstOrNull { it.id == connectionId }
            ?: return IntegrationActionResult(false, error = "اتصال موردنظر پیدا نشد.")
        if (!connection.enabled) return IntegrationActionResult(false, error = "این اتصال غیرفعال است.")
        val provider = providers[connection.providerId]
            ?: return IntegrationActionResult(false, error = "دریافت رویداد برای این Provider پیاده‌سازی نشده است.")
        if (IntegrationCapability.INBOUND_EVENTS !in provider.capabilities)
            return IntegrationActionResult(false, error = "این Provider دریافت رویداد ورودی ندارد.")
        return runCatching {
            when (provider) {
                is TelegramBotProvider -> provider.poll(connection) { event -> publishEvent(event) }
                is EmailProvider -> provider.poll(connection) { event -> publishEvent(event) }
                is WebsiteRestProvider -> provider.poll(connection) { event -> publishEvent(event) }
                else -> IntegrationActionResult(false, error = "Polling برای این Provider در دسترس نیست.")
            }
        }.getOrElse { IntegrationActionResult(false, error = it.message ?: "خطای دریافت رویداد") }
    }

    override fun observeEvents(): Flow<IntegrationEvent> = eventBus

    override fun pendingEvents(): List<IntegrationEvent> = synchronized(this) { readPendingEvents() }

    override fun acknowledgeEvents(eventIds: Set<String>) {
        if (eventIds.isEmpty()) return
        synchronized(this) { writePendingEvents(readPendingEvents().filterNot { it.id in eventIds }) }
    }

    override fun publishEvent(event: IntegrationEvent) {
        var added = false
        synchronized(this) {
            val pending = readPendingEvents().toMutableList()
            if (pending.none { it.id == event.id }) {
                check(pending.size < MAX_PENDING_EVENTS) {
                    "صف رویدادها پر است؛ ابتدا رویدادهای قبلی را پردازش و تأیید کن."
                }
                pending.add(event)
                writePendingEvents(pending)
                added = true
            }
        }
        if (added) eventBus.tryEmit(event)
    }

    private fun readPendingEvents(): List<IntegrationEvent> {
        val encrypted = preferences.getString(EVENTS_KEY, null) ?: return emptyList()
        val plain = decryptText(encrypted) ?: return emptyList()
        return runCatching {
            val array = JSONArray(plain)
            (0 until array.length()).map { index ->
                val item = array.getJSONObject(index)
                IntegrationEvent(
                    id = item.getString("id"),
                    connectionId = item.opt("connectionId").let { value -> if (value == null || value == JSONObject.NULL) null else value.toString() },
                    providerId = item.getString("providerId"),
                    type = item.getString("type"),
                    payload = item.optString("payload"),
                    occurredAtEpochMillis = item.optLong("occurredAtEpochMillis")
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun writePendingEvents(events: List<IntegrationEvent>) {
        val array = JSONArray()
        events.forEach { event ->
            array.put(JSONObject().put("id", event.id)
                .put("connectionId", event.connectionId ?: JSONObject.NULL)
                .put("providerId", event.providerId).put("type", event.type)
                .put("payload", event.payload)
                .put("occurredAtEpochMillis", event.occurredAtEpochMillis))
        }
        preferences.edit().putString(EVENTS_KEY, encryptText(array.toString())).apply()
    }

    private fun encryptText(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        return Base64.encodeToString(cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }

    private fun decryptText(encoded: String): String? = runCatching {
        val bytes = Base64.decode(encoded, Base64.NO_WRAP)
        require(bytes.size > IV_LENGTH)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, bytes.copyOfRange(0, IV_LENGTH)))
        String(cipher.doFinal(bytes.copyOfRange(IV_LENGTH, bytes.size)), Charsets.UTF_8)
    }.getOrNull()

    private fun encryptConnections(items: List<IntegrationConnection>): String {
        val json = JSONArray()
        items.forEach { c ->
            json.put(JSONObject().put("id", c.id).put("providerId", c.providerId)
                .put("name", c.name).put("baseUrl", c.baseUrl).put("method", c.method)
                .put("authType", c.authType.name).put("secret", c.secret)
                .put("apiKeyHeader", c.apiKeyHeader).put("headersJson", c.headersJson)
                .put("bodyTemplate", c.bodyTemplate).put("enabled", c.enabled)
                .put("configJson", c.configJson))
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
                enabled = o.optBoolean("enabled", true), configJson = o.optString("configJson", "{}"))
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
        private const val EVENTS_KEY = "encrypted_pending_events_v1"
        private const val MAX_PENDING_EVENTS = 500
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

private class TelegramBotProvider(
    private val preferences: android.content.SharedPreferences,
    override val id: String = ID,
    private val apiBase: String = "https://api.telegram.org/bot"
) : IntegrationProvider {
    override val capabilities = setOf(
        IntegrationCapability.OUTBOUND_ACTIONS, IntegrationCapability.OUTBOUND_MEDIA,
        IntegrationCapability.INBOUND_EVENTS, IntegrationCapability.MULTIPLE_CONNECTIONS,
        IntegrationCapability.POLLING
    )

    override suspend fun execute(connection: IntegrationConnection, action: IntegrationAction): IntegrationActionResult =
        withContext(Dispatchers.IO) {
            val method = (action.method ?: connection.method).ifBlank { "sendMessage" }
            require(method in setOf("getMe", "sendMessage", "sendPhoto", "sendDocument", "sendAudio", "sendVideo", "sendVoice", "sendAnimation", "sendMediaGroup", "sendLocation", "sendContact")) {
                "متد تلگرام پشتیبانی نمی‌شود."
            }
            val payload = JSONObject(action.body ?: connection.bodyTemplate.ifBlank { "{}" })
            if (method != "getMe" && !payload.has("chat_id")) payload.put("chat_id", connection.baseUrl)
            call(connection.secret, method, payload)
        }

    suspend fun poll(connection: IntegrationConnection, publish: (IntegrationEvent) -> Unit): IntegrationActionResult =
        withContext(Dispatchers.IO) {
            val key = "bot_offset_" + id + "_" + connection.id
            val offset = preferences.getLong(key, 0L)
            val query = if (offset > 0) "?offset=$offset&timeout=20" else "?timeout=20"
            val result = request(apiBase + connection.secret + "/getUpdates" + query, null)
            if (!result.success) return@withContext result
            val response = JSONObject(result.responseBody)
            val updates = response.optJSONArray("result") ?: JSONArray()
            var nextOffset = offset
            for (i in 0 until updates.length()) {
                val update = updates.getJSONObject(i)
                val updateId = update.optLong("update_id", -1L)
                if (updateId >= 0) nextOffset = maxOf(nextOffset, updateId + 1)
                val message = update.optJSONObject("message")
                    ?: update.optJSONObject("edited_message")
                    ?: update.optJSONObject("channel_post")
                    ?: update.optJSONObject("callback_query")
                    ?: update.optJSONObject("pre_checkout_query")
                publish(IntegrationEvent(
                    id = "${id}:${connection.id}:$updateId",
                    connectionId = connection.id, providerId = id,
                    type = when {
                        update.has("callback_query") -> "${id}.callback_query"
                        update.has("pre_checkout_query") -> "${id}.pre_checkout_query"
                        update.has("channel_post") -> "${id}.channel_post"
                        update.has("edited_message") -> "${id}.edited_message"
                        else -> "${id}.message"
                    },
                    payload = (message ?: update).toString(),
                    occurredAtEpochMillis = System.currentTimeMillis()
                ))
            }
            if (nextOffset > offset) preferences.edit().putLong(key, nextOffset).apply()
            IntegrationActionResult(true, result.statusCode, "رویدادهای دریافت‌شده: ${updates.length()}")
        }

    private fun call(token: String, method: String, payload: JSONObject): IntegrationActionResult =
        request(apiBase + token + "/" + method, payload)

    private fun request(url: String, payload: JSONObject?): IntegrationActionResult {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = if (payload == null) "GET" else "POST"
            connectTimeout = 12000
            readTimeout = 25000
            instanceFollowRedirects = false
            setRequestProperty("Accept", "application/json")
            if (payload != null) {
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                doOutput = true
            }
        }
        return try {
            if (payload != null) connection.outputStream.use {
                it.write(payload.toString().toByteArray(Charsets.UTF_8))
            }
            val code = connection.responseCode
            val stream = if (code in 200..399) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val apiOk = runCatching { JSONObject(body).optBoolean("ok", code in 200..299) }.getOrDefault(false)
            IntegrationActionResult(apiOk && code in 200..299, code, body.take(12000),
                if (apiOk && code in 200..299) null else "Telegram API: HTTP $code")
        } finally { connection.disconnect() }
    }

    companion object { const val ID = "telegram.bot" }
}

/**
 * Configurable REST event polling. The remote endpoint must expose a JSON array
 * and accept a configurable cursor query parameter; no public webhook is hosted.
 */
private class WebsiteRestProvider(
    private val preferences: android.content.SharedPreferences
) : IntegrationProvider {
    override val id = ID
    override val capabilities = setOf(
        IntegrationCapability.OUTBOUND_ACTIONS,
        IntegrationCapability.INBOUND_EVENTS,
        IntegrationCapability.MULTIPLE_CONNECTIONS,
        IntegrationCapability.POLLING
    )

    override suspend fun execute(
        connection: IntegrationConnection,
        action: IntegrationAction
    ): IntegrationActionResult = CustomHttpProvider().execute(connection, action)

    suspend fun poll(
        connection: IntegrationConnection,
        publish: (IntegrationEvent) -> Unit
    ): IntegrationActionResult = withContext(Dispatchers.IO) {
        val config = JSONObject(connection.configJson)
        val eventsUrl = config.optString("eventsUrl")
        require(eventsUrl.startsWith("https://", true)) { "برای دریافت رویداد، Events URL امن الزامی است." }
        val uri = URL(eventsUrl)
        require(uri.userInfo == null) { "اطلاعات ورود نباید داخل URL قرار بگیرد." }
        val cursorKey = "website_cursor_${connection.id}"
        val previousCursor = preferences.getString(cursorKey, "").orEmpty()
        val queryName = config.optString("cursorQueryParam", "since").ifBlank { "since" }
        val requestUrl = if (previousCursor.isBlank()) eventsUrl else {
            eventsUrl + (if (eventsUrl.contains("?")) "&" else "?") +
                java.net.URLEncoder.encode(queryName, "UTF-8") + "=" +
                java.net.URLEncoder.encode(previousCursor, "UTF-8")
        }
        val pollConnection = connection.copy(baseUrl = requestUrl, method = "GET", bodyTemplate = "")
        val result = CustomHttpProvider().execute(pollConnection, IntegrationAction(connection.id, "GET"))
        if (!result.success) return@withContext result
        val root = org.json.JSONTokener(result.responseBody).nextValue()
        val configArrayKey = config.optString("eventsArrayKey", "events").ifBlank { "events" }
        val events = when (root) {
            is JSONArray -> root
            is JSONObject -> root.optJSONArray(configArrayKey)
                ?: root.optJSONArray("data")
                ?: root.optJSONArray("result")
                ?: JSONArray().also { if (root.has(config.optString("eventIdField", "id"))) it.put(root) }
            else -> throw IllegalStateException("پاسخ Events API باید آرایه JSON یا شیء دارای آرایه رویداد باشد.")
        }
        val idField = config.optString("eventIdField", "id").ifBlank { "id" }
        var latestCursor = previousCursor
        for (index in 0 until events.length()) {
            val item = events.optJSONObject(index) ?: continue
            val payload = item.toString()
            val sourceId = item.optString(idField).ifBlank {
                MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
                    .joinToString("") { "%02x".format(it) }
            }
            publish(IntegrationEvent(
                id = "website:${connection.id}:$sourceId",
                connectionId = connection.id,
                providerId = ID,
                type = "website.event",
                payload = payload,
                occurredAtEpochMillis = System.currentTimeMillis()
            ))
            latestCursor = sourceId
        }
        if (latestCursor != previousCursor) preferences.edit().putString(cursorKey, latestCursor).apply()
        IntegrationActionResult(true, result.statusCode, "رویدادهای دریافت‌شده: ${events.length()}")
    }

    companion object { const val ID = "website.rest" }
}

/**
 * SMTP outbound and IMAP UID polling inbound. IMAP polling is best-effort through
 * WorkManager; attachments are not downloaded in this version.
 */
private class EmailProvider(
    private val preferences: android.content.SharedPreferences
) : IntegrationProvider {
    override val id = ID
    override val capabilities = setOf(
        IntegrationCapability.OUTBOUND_ACTIONS,
        IntegrationCapability.INBOUND_EVENTS,
        IntegrationCapability.MULTIPLE_CONNECTIONS,
        IntegrationCapability.POLLING
    )

    override suspend fun execute(
        connection: IntegrationConnection,
        action: IntegrationAction
    ): IntegrationActionResult = withContext(Dispatchers.IO) {
        val config = JSONObject(connection.configJson)
        val username = config.getString("username")
        val host = connection.baseUrl
        val port = config.optInt("smtpPort", 587)
        val operation = (action.method ?: connection.method).ifBlank { "test" }
        val testOnly = operation.equals("test", true) || operation.equals("GET", true)
        val properties = Properties().apply {
            put("mail.smtp.host", host)
            put("mail.smtp.port", port.toString())
            put("mail.smtp.auth", "true")
            put("mail.smtp.connectiontimeout", "15000")
            put("mail.smtp.timeout", "20000")
            put("mail.smtp.writetimeout", "20000")
            put("mail.smtp.ssl.checkserveridentity", "true")
            if (port == 465) put("mail.smtp.ssl.enable", "true") else {
                put("mail.smtp.starttls.enable", "true")
                put("mail.smtp.starttls.required", "true")
            }
        }
        val session = Session.getInstance(properties)
        val transport = session.getTransport("smtp")
        try {
            transport.connect(host, port, username, connection.secret)
            if (!testOnly) {
                val payload = JSONObject(action.body ?: connection.bodyTemplate.ifBlank { "{}" })
                val recipient = payload.getString("to")
                val message = MimeMessage(session).apply {
                    setFrom(InternetAddress(username))
                    setRecipients(Message.RecipientType.TO, InternetAddress.parse(recipient, false))
                    setSubject(payload.optString("subject"), "UTF-8")
                    val html = payload.optString("html")
                    if (html.isNotBlank()) setContent(html, "text/html; charset=UTF-8")
                    else setText(payload.optString("text"), "UTF-8")
                }
                transport.sendMessage(message, message.allRecipients)
            }
            IntegrationActionResult(true, 250, if (testOnly) "SMTP authentication successful" else "Email sent")
        } finally {
            runCatching { transport.close() }
        }
    }

    suspend fun poll(
        connection: IntegrationConnection,
        publish: (IntegrationEvent) -> Unit
    ): IntegrationActionResult = withContext(Dispatchers.IO) {
        val config = JSONObject(connection.configJson)
        val username = config.getString("username")
        val host = config.getString("imapHost")
        val port = config.optInt("imapPort", 993)
        val properties = Properties().apply {
            put("mail.imap.host", host)
            put("mail.imap.port", port.toString())
            put("mail.imap.ssl.enable", "true")
            put("mail.imap.ssl.checkserveridentity", "true")
            put("mail.imap.connectiontimeout", "15000")
            put("mail.imap.timeout", "20000")
            put("mail.imap.writetimeout", "20000")
        }
        val store = Session.getInstance(properties).getStore("imap")
        try {
            store.connect(host, port, username, connection.secret)
            val folder = store.getFolder("INBOX")
            folder.open(Folder.READ_ONLY)
            try {
                val uidFolder = folder as? UIDFolder
                    ?: throw IllegalStateException("IMAP server does not support UID operations.")
                val key = "email_uid_${connection.id}"
                val lastUid = preferences.getLong(key, 0L)
                val uidNext = uidFolder.getUIDNext()
                var highestProcessed = lastUid
                if (uidNext > lastUid + 1L) {
                    val messages = uidFolder.getMessagesByUID(lastUid + 1L, uidNext - 1L)
                    for (message in messages) {
                        val uid = uidFolder.getUID(message)
                        if (uid <= lastUid) continue
                        val from = message.from?.joinToString(", ") { it.toString() }.orEmpty()
                        val payload = JSONObject()
                            .put("uid", uid)
                            .put("from", from)
                            .put("subject", message.subject.orEmpty())
                            .put("sentAt", message.sentDate?.time ?: JSONObject.NULL)
                            .put("messageId", message.getHeader("Message-ID")?.firstOrNull() ?: JSONObject.NULL)
                            .put("text", extractText(message).take(20000))
                        publish(IntegrationEvent(
                            id = "email:${connection.id}:$uid",
                            connectionId = connection.id,
                            providerId = ID,
                            type = "email.message",
                            payload = payload.toString(),
                            occurredAtEpochMillis = message.sentDate?.time ?: System.currentTimeMillis()
                        ))
                        highestProcessed = maxOf(highestProcessed, uid)
                    }
                }
                if (uidNext > 0L) highestProcessed = maxOf(highestProcessed, uidNext - 1L)
                preferences.edit().putLong(key, highestProcessed).apply()
                IntegrationActionResult(true, 200, "ایمیل‌های جدید: ${maxOf(0L, highestProcessed - lastUid)}")
            } finally {
                folder.close(false)
            }
        } finally {
            runCatching { store.close() }
        }
    }

    private fun extractText(part: Part): String = runCatching {
        when {
            part.isMimeType("text/plain") -> part.content?.toString().orEmpty()
            part.isMimeType("text/html") -> part.content?.toString().orEmpty()
            part.isMimeType("multipart/*") -> {
                val multipart = part.content as Multipart
                (0 until multipart.count).asSequence()
                    .map { extractText(multipart.getBodyPart(it)) }
                    .firstOrNull { it.isNotBlank() }.orEmpty()
            }
            else -> ""
        }
    }.getOrDefault("")

    companion object { const val ID = "email.smtp" }
}

/**
 * Official Meta Graph send adapters. Incoming messages are intentionally not
 * advertised: Meta delivers them through public webhooks, which a phone-only
 * app cannot host reliably without a public relay.
 */
private class MetaMessagingProvider(
    override val id: String,
    private val isWhatsApp: Boolean
) : IntegrationProvider {
    override val capabilities = setOf(
        IntegrationCapability.OUTBOUND_ACTIONS,
        IntegrationCapability.OUTBOUND_MEDIA,
        IntegrationCapability.MULTIPLE_CONNECTIONS
    )

    override suspend fun execute(
        connection: IntegrationConnection,
        action: IntegrationAction
    ): IntegrationActionResult = withContext(Dispatchers.IO) {
        val version = JSONObject(connection.configJson).optString("apiVersion", "v27.0").ifBlank { "v27.0" }
        require(version.matches(Regex("v[0-9]+\\.[0-9]+"))) { "نسخه Graph API نامعتبر است." }
        require(connection.baseUrl.matches(Regex("[0-9]+"))) { "شناسه حساب نامعتبر است." }
        val operation = (action.method ?: connection.method).ifBlank { "test" }
        val testOnly = operation.equals("test", true) || operation.equals("getMe", true) ||
            operation.equals("GET", true)
        val url = URL("https://graph.facebook.com/$version/${connection.baseUrl}" +
            if (testOnly) "?fields=id" else "/messages")
        val request = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = if (testOnly) "GET" else "POST"
            connectTimeout = 15000
            readTimeout = 25000
            instanceFollowRedirects = false
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer ${connection.secret}")
            if (!testOnly) {
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                doOutput = true
            }
        }
        try {
            if (!testOnly) {
                val payload = JSONObject(action.body ?: connection.bodyTemplate.ifBlank { "{}" })
                if (isWhatsApp && !payload.has("messaging_product")) payload.put("messaging_product", "whatsapp")
                request.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = request.responseCode
            val stream = if (code in 200..299) request.inputStream else request.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val success = code in 200..299
            IntegrationActionResult(success, code, body.take(12000),
                if (success) null else "Meta Graph API: HTTP $code")
        } finally {
            request.disconnect()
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
            val requestedMethod = action.method ?: connection.method
            val method = if (requestedMethod.equals("test", true)) "GET" else requestedMethod.uppercase()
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
