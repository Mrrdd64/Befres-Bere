package ir.RSL.BefresBere.core.integrationapi

import kotlinx.coroutines.flow.Flow

enum class IntegrationCapability {
    OUTBOUND_ACTIONS,
    OUTBOUND_MEDIA,
    INBOUND_EVENTS,
    INBOUND_MEDIA,
    MULTIPLE_CONNECTIONS,
    POLLING
}

enum class IntegrationAuthType { NONE, BEARER, API_KEY }

enum class ProviderAvailability { READY, CONFIGURATION_REQUIRED, LIMITED, DEVELOPMENT_REQUIRED }

data class IntegrationProviderInfo(
    val id: String,
    val title: String,
    val description: String,
    val guide: String,
    val availability: ProviderAvailability,
    val capabilities: Set<IntegrationCapability>
)

/**
 * The catalog describes real support separately from the presence of a setup screen.
 * A provider must never be treated as operational only because it appears in the UI.
 */
object IntegrationProviderCatalog {
    val all = listOf(
        IntegrationProviderInfo(
            "telegram.bot", "تلگرام", "اتصال ربات تلگرام با Bot API",
            "از BotFather توکن ربات را بگیر. برای ارسال، شناسه عددی چت یا شناسه کانال عمومی را وارد کن. برای دریافت پیام، ربات نباید Webhook فعال داشته باشد؛ دریافت در این نسخه با polling انجام می‌شود.",
            ProviderAvailability.READY,
            setOf(IntegrationCapability.OUTBOUND_ACTIONS, IntegrationCapability.OUTBOUND_MEDIA,
                IntegrationCapability.INBOUND_EVENTS, IntegrationCapability.MULTIPLE_CONNECTIONS,
                IntegrationCapability.POLLING)
        ),
        IntegrationProviderInfo(
            "bale.bot", "بله", "اتصال بازوی بله با Bot API رسمی",
            "توکن را از @botfather در بله دریافت کن. ارسال پیام و رسانه با URL یا file_id و دریافت Updateها با getUpdates/Long Polling پشتیبانی می‌شود. برای Polling نباید Webhook فعال باشد؛ آپدیت‌های دریافت‌نشده طبق مستندات بله تا ۲۴ ساعت نگهداری می‌شوند.",
            ProviderAvailability.READY,
            setOf(IntegrationCapability.OUTBOUND_ACTIONS, IntegrationCapability.OUTBOUND_MEDIA,
                IntegrationCapability.INBOUND_EVENTS, IntegrationCapability.MULTIPLE_CONNECTIONS,
                IntegrationCapability.POLLING)
        ),
        IntegrationProviderInfo(
            "instagram.graph", "اینستاگرام", "ارسال پیام با Instagram Messaging API از طریق Meta Graph",
            "برای ارسال: حساب حرفه‌ای واجد شرایط، شناسه حساب، Page Access Token و مجوزهای تأییدشده Meta لازم است. این اتصال ارسال پیام و رسانه با بدنه رسمی API را پشتیبانی می‌کند. دریافت پیام به Webhook عمومی Meta نیاز دارد و روی گوشی به‌تنهایی میزبانی نمی‌شود.",
            ProviderAvailability.LIMITED, setOf(IntegrationCapability.OUTBOUND_ACTIONS, IntegrationCapability.OUTBOUND_MEDIA, IntegrationCapability.MULTIPLE_CONNECTIONS)
        ),
        IntegrationProviderInfo(
            "whatsapp.cloud", "واتساپ", "ارسال پیام با WhatsApp Business Platform / Cloud API",
            "برای ارسال: حساب WhatsApp Business، Phone Number ID، توکن دسترسی و نسخه Graph API لازم است. ارسال متن و رسانه از طریق بدنه رسمی messages انجام می‌شود. دریافت پیام و وضعیت‌ها به Webhook عمومی Meta نیاز دارد و روی گوشی به‌تنهایی میزبانی نمی‌شود.",
            ProviderAvailability.LIMITED, setOf(IntegrationCapability.OUTBOUND_ACTIONS, IntegrationCapability.OUTBOUND_MEDIA, IntegrationCapability.MULTIPLE_CONNECTIONS)
        ),
        IntegrationProviderInfo(
            "email.smtp", "ایمیل", "ارسال SMTP و دریافت ایمیل با IMAP امن",
            "برای ارسال، SMTP روی پورت 465 با SSL یا 587 با STARTTLS پشتیبانی می‌شود. دریافت از INBOX با IMAP روی TLS/993 و UID polling انجام می‌شود. نام کاربری کامل ایمیل و App Password لازم است؛ پیوست‌ها در این نسخه دانلود نمی‌شوند.",
            ProviderAvailability.CONFIGURATION_REQUIRED,
            setOf(IntegrationCapability.OUTBOUND_ACTIONS, IntegrationCapability.INBOUND_EVENTS,
                IntegrationCapability.MULTIPLE_CONNECTIONS, IntegrationCapability.POLLING)
        ),
        IntegrationProviderInfo(
            "website.rest", "سایت", "اتصال REST و دریافت رویداد از API سایت",
            "برای عملیات خروجی، HTTPS endpoint و احراز هویت را تنظیم کن. برای دریافت رویداد، Events URL باید آرایه JSON برگرداند و پارامتر cursor (پیش‌فرض since) را پشتیبانی کند؛ کلید آرایه و شناسه رویداد قابل تنظیم است.",
            ProviderAvailability.CONFIGURATION_REQUIRED,
            setOf(IntegrationCapability.OUTBOUND_ACTIONS, IntegrationCapability.INBOUND_EVENTS,
                IntegrationCapability.MULTIPLE_CONNECTIONS, IntegrationCapability.POLLING)
        ),
        IntegrationProviderInfo(
            "sms.gateway", "پیامک", "ارسال از طریق درگاه پیامکی HTTPS",
            "برای هر ارائه‌دهنده، endpoint، متد، احراز هویت، headers و بدنه JSON را مطابق مستندات همان پنل تنظیم کن. این روش با ارسال پیامک از سیم‌کارت گوشی متفاوت است؛ دریافت وضعیت/پیامک ورودی فقط در صورت ارائه API قابل Polling یا Webhook عمومی ممکن است.",
            ProviderAvailability.CONFIGURATION_REQUIRED,
            setOf(IntegrationCapability.OUTBOUND_ACTIONS, IntegrationCapability.MULTIPLE_CONNECTIONS)
        ),
        IntegrationProviderInfo(
            "custom.http", "سفارشی", "اتصال REST دلخواه با HTTPS",
            "برای سرویس‌هایی که Provider اختصاصی ندارند، endpoint، متد، احراز هویت، header و بدنه JSON را وارد کن.",
            ProviderAvailability.READY,
            setOf(IntegrationCapability.OUTBOUND_ACTIONS, IntegrationCapability.MULTIPLE_CONNECTIONS)
        )
    )

    fun find(id: String): IntegrationProviderInfo? = all.firstOrNull { it.id == id }
}

data class IntegrationConnection(
    val id: String,
    val providerId: String,
    val name: String,
    val baseUrl: String,
    val method: String = "GET",
    val authType: IntegrationAuthType = IntegrationAuthType.NONE,
    val secret: String = "",
    val apiKeyHeader: String = "X-API-Key",
    val headersJson: String = "{}",
    val bodyTemplate: String = "{}",
    val enabled: Boolean = true,
    val configJson: String = "{}"
)

data class IntegrationAction(
    val connectionId: String,
    val method: String? = null,
    val body: String? = null
)

data class IntegrationActionResult(
    val success: Boolean,
    val statusCode: Int? = null,
    val responseBody: String = "",
    val error: String? = null
)

data class IntegrationEvent(
    val id: String,
    val connectionId: String?,
    val providerId: String,
    val type: String,
    val payload: String,
    val occurredAtEpochMillis: Long
)

/** Stable internal API. Feature modules never depend on an external protocol. */
interface IntegrationClient {
    fun connections(): List<IntegrationConnection>
    fun saveConnection(connection: IntegrationConnection)
    fun deleteConnection(connectionId: String)
    suspend fun execute(action: IntegrationAction): IntegrationActionResult
    suspend fun pollIncomingEvents(connectionId: String): IntegrationActionResult =
        IntegrationActionResult(false, error = "دریافت رویداد برای این Provider هنوز پیاده‌سازی نشده است.")
    fun observeEvents(): Flow<IntegrationEvent>
    fun publishEvent(event: IntegrationEvent)
    fun pendingEvents(): List<IntegrationEvent> = emptyList()
    fun acknowledgeEvents(eventIds: Set<String>) {}
}

interface IntegrationProvider {
    val id: String
    val capabilities: Set<IntegrationCapability>
    suspend fun execute(connection: IntegrationConnection, action: IntegrationAction): IntegrationActionResult
}
