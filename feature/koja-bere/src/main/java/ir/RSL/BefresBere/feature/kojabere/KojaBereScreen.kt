package ir.RSL.BefresBere.feature.kojabere

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import ir.RSL.BefresBere.core.integrationapi.*
import ir.RSL.BefresBere.core.integrationruntime.IntegrationRuntime
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID

@Composable
fun KojaBereScreen() {
    val context = LocalContext.current
    val client = remember(context) { IntegrationRuntime.get(context) }
    val connections = remember { mutableStateListOf<IntegrationConnection>().apply { addAll(client.connections()) } }
    var selectedProvider by remember { mutableStateOf<String?>(null) }

    if (selectedProvider == null) {
        ProviderCatalogScreen(connections) { selectedProvider = it }
    } else {
        ProviderConnectionsScreen(
            providerId = selectedProvider!!, connections = connections, client = client,
            onBack = { selectedProvider = null },
            onSave = { item -> client.saveConnection(item); updateConnection(connections, item) }
        )
    }
}

@Composable
private fun ProviderCatalogScreen(connections: List<IntegrationConnection>, onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("کجا بره؟", style = MaterialTheme.typography.headlineMedium)
        Text("سرویس را انتخاب کن؛ ساخت و مدیریت اتصال‌ها در صفحه اختصاصی همان سرویس انجام می‌شود.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            items(IntegrationProviderCatalog.all, key = { it.id }) { provider ->
                val count = connections.count { it.providerId == provider.id }
                Card(onClick = { onOpen(provider.id) }, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(provider.title, style = MaterialTheme.typography.titleMedium)
                            Text(provider.description, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                provider.capabilities.joinToString(" • ") { capabilityLabel(it) }.ifBlank { "قابلیت اجرایی هنوز فعال نیست" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatusLabel(provider.availability)
                                Text("$count اتصال", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text("ورود  ›", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

private fun capabilityLabel(capability: IntegrationCapability): String = when (capability) {
    IntegrationCapability.OUTBOUND_ACTIONS -> "ارسال پیام/درخواست"
    IntegrationCapability.OUTBOUND_MEDIA -> "ارسال رسانه"
    IntegrationCapability.INBOUND_EVENTS -> "دریافت رویداد"
    IntegrationCapability.INBOUND_MEDIA -> "دریافت رسانه"
    IntegrationCapability.MULTIPLE_CONNECTIONS -> "چند اتصال"
    IntegrationCapability.POLLING -> "دریافت دوره‌ای"
}

@Composable
private fun StatusLabel(status: ProviderAvailability) {
    val label = when (status) {
        ProviderAvailability.READY -> "آماده"
        ProviderAvailability.CONFIGURATION_REQUIRED -> "نیازمند تنظیم"
        ProviderAvailability.LIMITED -> "دارای محدودیت"
        ProviderAvailability.DEVELOPMENT_REQUIRED -> "در حال توسعه"
    }
    val color = when (status) {
        ProviderAvailability.READY -> MaterialTheme.colorScheme.primary
        ProviderAvailability.CONFIGURATION_REQUIRED -> MaterialTheme.colorScheme.tertiary
        ProviderAvailability.LIMITED, ProviderAvailability.DEVELOPMENT_REQUIRED -> MaterialTheme.colorScheme.error
    }
    Text(label, color = color, style = MaterialTheme.typography.labelSmall)
}

@Composable
private fun ProviderConnectionsScreen(
    providerId: String,
    connections: SnapshotStateList<IntegrationConnection>,
    client: IntegrationClient,
    onBack: () -> Unit,
    onSave: (IntegrationConnection) -> Unit
) {
    val provider = IntegrationProviderCatalog.find(providerId) ?: return
    val ownConnections = connections.filter { it.providerId == providerId }
    var editorOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<IntegrationConnection?>(null) }
    var runningId by remember { mutableStateOf<String?>(null) }
    var resultById by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(providerId, ownConnections.map { it.id to it.enabled }) {
        if (providerId in setOf("telegram.bot", "bale.bot", "email.smtp", "website.rest")) {
            while (isActive) {
                ownConnections.filter { it.enabled }.forEach { connection -> client.pollIncomingEvents(connection.id) }
                delay(if (providerId in setOf("email.smtp", "website.rest")) 30000 else 5000)
            }
        }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ بازگشت") }
            Text(provider.title, style = MaterialTheme.typography.headlineSmall)
        }
        Text(provider.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(provider.guide, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (providerId in setOf("telegram.bot", "email.smtp")) {
            Text("دریافت هنگام باز بودن صفحه سریع‌تر انجام می‌شود. در پس‌زمینه، WorkManager با فاصله حداقل ۱۵ دقیقه تلاش می‌کند؛ اجرای آن ممکن است به‌دلیل محدودیت‌های اندروید به تأخیر بیفتد.",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("اتصال‌های من (${ownConnections.size})", style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f))
            Button(onClick = { editing = null; editorOpen = true }) { Text("+ اتصال جدید") }
        }
        if (ownConnections.isEmpty()) {
            Card(Modifier.fillMaxWidth()) { Text("هنوز اتصالی برای ${provider.title} نساخته‌ای.", Modifier.padding(16.dp)) }
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ownConnections, key = { it.id }) { connection ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(connection.name, style = MaterialTheme.typography.titleMedium)
                                    Text(provider.title, style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(checked = connection.enabled, onCheckedChange = { onSave(connection.copy(enabled = it)) })
                            }
                            resultById[connection.id]?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                OutlinedButton(
                                    enabled = connection.enabled && runningId == null &&
                                        (provider.availability == ProviderAvailability.READY ||
                                            provider.availability == ProviderAvailability.CONFIGURATION_REQUIRED ||
                                            providerId in setOf("instagram.graph", "whatsapp.cloud")),
                                    onClick = {
                                        runningId = connection.id
                                        scope.launch {
                                            val method = when (providerId) {
                                                "telegram.bot", "bale.bot" -> "getMe"
                                                "email.smtp", "instagram.graph", "whatsapp.cloud", "sms.gateway" -> "test"
                                                else -> null
                                            }
                                            val result = client.execute(IntegrationAction(connection.id, method))
                                            resultById = resultById + (connection.id to
                                                if (result.success) "اتصال موفق • HTTP ${result.statusCode}"
                                                else "ناموفق • ${result.error ?: "خطا"}")
                                            runningId = null
                                        }
                                    }
                                ) { Text(if (runningId == connection.id) "در حال تست" else "تست") }
                                OutlinedButton(onClick = { editing = connection; editorOpen = true }) { Text("ویرایش") }
                                TextButton(onClick = {
                                    client.deleteConnection(connection.id)
                                    connections.removeAll { it.id == connection.id }
                                    resultById = resultById - connection.id
                                }) { Text("حذف") }
                            }
                        }
                    }
                }
            }
        }
    }
    if (editorOpen) {
        ProviderConnectionEditor(providerId, editing, onDismiss = { editorOpen = false }) {
            onSave(it)
            editorOpen = false
        }
    }
}

@Composable
private fun ProviderConnectionEditor(
    providerId: String,
    initial: IntegrationConnection?,
    onDismiss: () -> Unit,
    onSave: (IntegrationConnection) -> Unit
) {
    val provider = IntegrationProviderCatalog.find(providerId) ?: return
    val config = remember(initial) { runCatching { JSONObject(initial?.configJson ?: "{}") }.getOrDefault(JSONObject()) }
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var endpoint by remember(initial) { mutableStateOf(initial?.baseUrl.orEmpty()) }
    var secret by remember(initial) { mutableStateOf(initial?.secret.orEmpty()) }
    var method by remember(initial) { mutableStateOf(initial?.method ?: when (providerId) {
        "telegram.bot", "bale.bot" -> "sendMessage"
        "email.smtp" -> "send"
        "instagram.graph", "whatsapp.cloud" -> "sendMessage"
        else -> "GET"
    }) }
    var authText by remember(initial) { mutableStateOf(initial?.authType?.name ?: "NONE") }
    var apiHeader by remember(initial) { mutableStateOf(initial?.apiKeyHeader ?: "X-API-Key") }
    var headers by remember(initial) { mutableStateOf(initial?.headersJson ?: "{}") }
    var body by remember(initial) { mutableStateOf(initial?.bodyTemplate ?: "{}") }
    var fieldA by remember(initial) { mutableStateOf(config.optString("eventsUrl", config.optString("apiVersion", config.optString("smtpPort", config.optString("fieldA", if (providerId in setOf("instagram.graph", "whatsapp.cloud")) "v27.0" else if (providerId == "email.smtp") "587" else ""))))) }
    var fieldB by remember(initial) { mutableStateOf(config.optString("username", config.optString("eventsArrayKey", config.optString("fieldB", if (providerId == "website.rest") "events" else "")))) }
    var fieldC by remember(initial) { mutableStateOf(config.optString("imapHost", config.optString("eventIdField", config.optString("fieldC", if (providerId == "website.rest") "id" else "")))) }
    var fieldD by remember(initial) { mutableStateOf(config.optString("imapPort", config.optString("cursorQueryParam", config.optString("fieldD", if (providerId == "website.rest") "since" else "993")))) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "اتصال جدید ${provider.title}" else "ویرایش اتصال ${provider.title}") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 540.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)) {
                HelpField(name, { name = it }, "نام اتصال", "یک نام دلخواه برای تشخیص این حساب وارد کن؛ مثلاً «ربات اطلاع‌رسانی».")
                when (providerId) {
                    "telegram.bot" -> {
                        HelpField(secret, { secret = it }, "توکن ربات", "توکن را از BotFather بگیر. این مقدار محرمانه است.", true)
                        HelpField(endpoint, { endpoint = it }, "Chat ID / شناسه مقصد", "شناسه عددی چت یا شناسه عمومی کانال مانند @my_channel.")
                        HelpField(method, { method = it }, "عملیات پیش‌فرض", "یکی از sendMessage، sendPhoto یا sendDocument را وارد کن.")
                        HelpField(body, { body = it }, "بدنه JSON", "برای پیام متنی نمونه: {\"text\":\"سلام\"}. شناسه مقصد خودکار اضافه می‌شود.")
                    }
                    "custom.http", "website.rest" -> {
                        HelpField(endpoint, { endpoint = it }, "آدرس کامل API (HTTPS)", "آدرس endpoint را از مستندات سرویس بگیر؛ فقط HTTPS پذیرفته می‌شود.")
                        HelpField(method, { method = it.uppercase() }, "متد HTTP", "یکی از GET، POST، PUT یا DELETE.")
                        HelpField(authText, { authText = it.uppercase() }, "نوع احراز هویت", "NONE بدون کلید، BEARER برای Authorization یا API_KEY برای هدر اختصاصی.")
                        if (authText != "NONE") HelpField(secret, { secret = it }, "توکن / کلید API", "کلید را از پنل سرویس بگیر و با کسی به اشتراک نگذار.", true)
                        if (authText == "API_KEY") HelpField(apiHeader, { apiHeader = it }, "نام Header کلید", "مثلاً X-API-Key؛ دقیقاً مطابق مستندات API.")
                        HelpField(headers, { headers = it }, "Headers JSON", "هدرهای اضافی در قالب شیء JSON؛ مثال: {\"Accept\":\"application/json\"}.")
                        HelpField(body, { body = it }, "بدنه درخواست JSON", "بدنه‌ای که سرویس مقصد انتظار دارد.")
                        if (providerId == "website.rest") {
                            HelpField(fieldA, { fieldA = it }, "Events URL (HTTPS)", "آدرس endpoint دریافت رویداد که آرایه JSON برمی‌گرداند.")
                            HelpField(fieldB, { fieldB = it }, "کلید آرایه رویداد", "نام کلید آرایه در پاسخ؛ پیش‌فرض events و جایگزین‌های data/result نیز پشتیبانی می‌شوند.")
                            HelpField(fieldC, { fieldC = it }, "فیلد شناسه رویداد", "فیلدی که شناسه یکتای رویداد را در هر عضو نگه می‌دارد؛ پیش‌فرض id.")
                            HelpField(fieldD, { fieldD = it }, "نام پارامتر Cursor", "نام پارامتری که API برای دریافت رویدادهای جدید می‌پذیرد؛ پیش‌فرض since.")
                        }
                    }
                    "bale.bot" -> {
                        HelpField(secret, { secret = it }, "توکن ربات بله", "توکن را از @botfather در بله دریافت کن؛ Bot API رسمی بله پشتیبانی می‌شود.", true)
                        HelpField(endpoint, { endpoint = it }, "شناسه مقصد", "شناسه چت یا مقصد را از مستندات رسمی بله بگیر.")
                        HelpField(method, { method = it }, "عملیات پیش‌فرض", "مانند sendMessage، sendPhoto یا sendDocument.")
                        HelpField(body, { body = it }, "بدنه JSON", "نمونه پیام: {\"text\":\"سلام\"}. شناسه مقصد به‌صورت خودکار اضافه می‌شود.")
                    }
                    "instagram.graph" -> {
                        HelpField(endpoint, { endpoint = it }, "شناسه حساب Instagram", "شناسه حساب حرفه‌ای متصل به Meta.")
                        HelpField(secret, { secret = it }, "Access Token", "توکن با مجوزهای لازم از Meta Developer Dashboard.", true)
                        HelpField(fieldA, { fieldA = it }, "نسخه Graph API", "نسخه فعال Graph API را مطابق مستندات Meta وارد کن؛ مقدار پیش‌فرض v27.0 است.")
                        HelpField(body, { body = it }, "بدنه پیام JSON", "بدنه رسمی Instagram Send API؛ نمونه: {\"recipient\":{\"id\":\"IG_SCOPED_ID\"},\"message\":{\"text\":\"سلام\"}}.")
                    }
                    "whatsapp.cloud" -> {
                        HelpField(endpoint, { endpoint = it }, "Phone Number ID", "شناسه شماره تلفن را از WhatsApp Business Platform بگیر.")
                        HelpField(secret, { secret = it }, "Access Token", "توکن دسترسی Cloud API از Meta.", true)
                        HelpField(fieldA, { fieldA = it }, "نسخه Graph API", "نسخه فعال Graph API را مطابق مستندات Meta وارد کن؛ مقدار پیش‌فرض v27.0 است.")
                        HelpField(body, { body = it }, "بدنه پیام JSON", "بدنه رسمی WhatsApp messages؛ نمونه: {\"messaging_product\":\"whatsapp\",\"to\":\"98912...\",\"type\":\"text\",\"text\":{\"body\":\"سلام\"}}.")
                    }
                    "email.smtp" -> {
                        HelpField(endpoint, { endpoint = it }, "SMTP Host", "میزبان SMTP ارائه‌دهنده ایمیل؛ مثال smtp.example.com.")
                        HelpField(fieldA, { fieldA = it }, "SMTP Port", "پورت SMTP؛ معمولاً 465 یا 587.")
                        HelpField(fieldB, { fieldB = it }, "نام کاربری ایمیل", "معمولاً نشانی کامل ایمیل.")
                        HelpField(secret, { secret = it }, "App Password", "رمز اختصاصی برنامه؛ رمز اصلی حساب را وارد نکن.", true)
                        HelpField(fieldC, { fieldC = it }, "IMAP Host", "برای دریافت ایمیل، میزبان IMAP را جداگانه وارد کن.")
                        HelpField(fieldD, { fieldD = it }, "IMAP Port", "در این نسخه اتصال امن IMAP روی پورت 993 پشتیبانی می‌شود.")
                        HelpField(body, { body = it }, "بدنه ایمیل JSON", "نمونه: {\"to\":\"user@example.com\",\"subject\":\"عنوان\",\"text\":\"متن پیام\"}. برای HTML از فیلد html استفاده کن.")
                    }
                    "sms.gateway" -> {
                        HelpField(endpoint, { endpoint = it }, "آدرس کامل HTTPS", "endpoint ارسال پیامک را از مستندات پنل ارائه‌دهنده بگیر.")
                        HelpField(method, { method = it.uppercase() }, "متد HTTP", "متد ارسال مطابق مستندات درگاه؛ معمولاً POST.")
                        HelpField(authText, { authText = it.uppercase() }, "نوع احراز هویت", "NONE، BEARER یا API_KEY مطابق مستندات درگاه.")
                        if (authText != "NONE") HelpField(secret, { secret = it }, "توکن / کلید API", "کلید محرمانه درگاه پیامکی.", true)
                        if (authText == "API_KEY") HelpField(apiHeader, { apiHeader = it }, "نام Header کلید", "نام دقیق هدر API Key طبق مستندات درگاه.")
                        HelpField(headers, { headers = it }, "Headers JSON", "هدرهای اضافی در قالب JSON.")
                        HelpField(fieldA, { fieldA = it }, "شماره فرستنده", "خط خدماتی یا شماره‌ای که پنل برای ارسال در اختیارت گذاشته است.")
                        HelpField(body, { body = it }, "بدنه درخواست JSON", "ساختار دقیق درخواست را از مستندات پنل بگیر؛ فیلدهای گیرنده و متن را در بدنه قرار بده.")
                    }
                }
                if (providerId in setOf("instagram.graph", "whatsapp.cloud")) {
                    Text("ارسال پیام و رسانه از API رسمی Meta فعال است. دریافت پیام و وضعیت‌ها به Webhook عمومی نیاز دارد؛ این برنامه روی گوشی endpoint عمومی میزبانی نمی‌کند و دریافت مستقیم در این اتصال فعال نیست.",
                        color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodySmall)
                } else if (provider.availability == ProviderAvailability.DEVELOPMENT_REQUIRED) {
                    Text("این سرویس فعلاً فقط تنظیمات را ذخیره می‌کند؛ adapter اجرایی آن هنوز پیاده‌سازی و تأیید نشده است.",
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(onClick = {
                error = when {
                    name.isBlank() -> "نام اتصال را وارد کن."
                    providerId in setOf("telegram.bot", "bale.bot") && secret.isBlank() -> "توکن ربات الزامی است."
                    providerId == "telegram.bot" && endpoint.isBlank() -> "شناسه مقصد الزامی است."
                    providerId == "email.smtp" && endpoint.isBlank() -> "SMTP Host الزامی است."
                    providerId == "email.smtp" && secret.isBlank() -> "App Password الزامی است."
                    providerId == "email.smtp" && !fieldB.contains("@") -> "نام کاربری باید نشانی ایمیل کامل باشد."
                    providerId == "email.smtp" && fieldA != "465" && fieldA != "587" -> "SMTP Port باید 465 یا 587 باشد."
                    providerId == "email.smtp" && fieldC.isBlank() -> "IMAP Host الزامی است."
                    providerId == "email.smtp" && fieldD.toIntOrNull() != 993 -> "IMAP Port باید 993 باشد."
                    providerId == "email.smtp" && runCatching { JSONObject(body.ifBlank { "{}" }) }.isFailure -> "بدنه ایمیل باید JSON معتبر باشد."
                    providerId == "website.rest" && !fieldA.startsWith("https://", true) -> "Events URL باید HTTPS باشد."
                    providerId in setOf("custom.http", "website.rest", "sms.gateway") &&
                        !endpoint.startsWith("https://", true) -> "آدرس باید HTTPS باشد."
                    providerId in setOf("custom.http", "sms.gateway") && method !in setOf("GET", "POST", "PUT", "DELETE") -> "متد HTTP معتبر نیست."
                    providerId in setOf("custom.http", "sms.gateway") && runCatching { JSONObject(headers.ifBlank { "{}" }) }.isFailure -> "Headers باید JSON معتبر باشد."
                    providerId in setOf("custom.http", "sms.gateway") && method != "GET" && runCatching { JSONObject(body.ifBlank { "{}" }) }.isFailure -> "بدنه باید JSON معتبر باشد."
                    providerId in setOf("custom.http", "sms.gateway") && authText == "API_KEY" && apiHeader.isBlank() -> "نام Header کلید الزامی است."
                    else -> null
                }
                if (error == null) {
                    val configOut = JSONObject()
                    if (providerId in setOf("instagram.graph", "whatsapp.cloud")) {
                        configOut.put("apiVersion", fieldA.trim().ifBlank { "v27.0" })
                    } else if (fieldA.isNotBlank()) configOut.put("fieldA", fieldA.trim())
                    if (fieldB.isNotBlank()) configOut.put("fieldB", fieldB.trim())
                    if (fieldC.isNotBlank()) configOut.put("fieldC", fieldC.trim())
                    onSave(IntegrationConnection(
                        id = initial?.id ?: UUID.randomUUID().toString(), providerId = providerId,
                        name = name.trim(), baseUrl = endpoint.trim(), method = method.trim(),
                        authType = runCatching { IntegrationAuthType.valueOf(authText) }.getOrDefault(IntegrationAuthType.NONE),
                        secret = secret, apiKeyHeader = apiHeader.trim(),
                        headersJson = headers.ifBlank { "{}" }, bodyTemplate = body.ifBlank { "{}" },
                        enabled = initial?.enabled ?: true, configJson = configOut.toString()
                    ))
                }
            }) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@Composable
private fun HelpField(value: String, onValueChange: (String) -> Unit, label: String, helpText: String, secret: Boolean = false) {
    var showHelp by remember(label) { mutableStateOf(false) }
    OutlinedTextField(
        value = value, onValueChange = onValueChange, modifier = Modifier.fillMaxWidth(),
        label = { Text(label) }, singleLine = true,
        visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        trailingIcon = { TextButton(onClick = { showHelp = true }) { Text("?") } }
    )
    if (showHelp) AlertDialog(
        onDismissRequest = { showHelp = false },
        confirmButton = { TextButton(onClick = { showHelp = false }) { Text("متوجه شدم") } },
        title = { Text(label) }, text = { Text(helpText) }
    )
}

private fun updateConnection(list: SnapshotStateList<IntegrationConnection>, item: IntegrationConnection) {
    val index = list.indexOfFirst { it.id == item.id }
    if (index >= 0) list[index] = item else list.add(0, item)
}
