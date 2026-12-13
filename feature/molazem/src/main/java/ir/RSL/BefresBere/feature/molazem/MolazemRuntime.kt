package ir.RSL.BefresBere.feature.molazem

import android.content.Context
import ir.RSL.BefresBere.core.orchestrationapi.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class SharedPreferencesAutomationRepository(context: Context) : AutomationRepository {
    private val prefs = context.applicationContext.getSharedPreferences("molazem_automations", Context.MODE_PRIVATE)

    @Synchronized
    override fun all(): List<AutomationDefinition> =
        decode(prefs.getString(KEY, "[]") ?: "[]").sortedByDescending { it.updatedAtEpochMillis }

    @Synchronized
    override fun find(id: String) = all().firstOrNull { it.id == id }

    @Synchronized
    override fun save(definition: AutomationDefinition) {
        prefs.edit().putString(KEY, encode(all().filterNot { it.id == definition.id } + definition)).apply()
    }

    @Synchronized
    override fun delete(id: String) {
        prefs.edit().putString(KEY, encode(all().filterNot { it.id == id })).apply()
    }

    private fun encode(items: List<AutomationDefinition>) = JSONArray().apply {
        items.forEach { automation ->
            put(JSONObject()
                .put("id", automation.id)
                .put("name", automation.name)
                .put("enabled", automation.enabled)
                .put("created", automation.createdAtEpochMillis)
                .put("updated", automation.updatedAtEpochMillis)
                .put("kind", automation.kind.name)
                .put("schedule", automation.schedule?.let { schedule -> JSONObject()
                    .put("frequency", schedule.frequency.name)
                    .put("minute", schedule.minute)
                    .put("hour", schedule.hour)
                    .put("dayOfWeek", schedule.dayOfWeek)
                    .put("dayOfMonth", schedule.dayOfMonth)
                } ?: JSONObject.NULL)
                .put("trigger", JSONObject()
                    .put("provider", automation.trigger.providerId)
                    .put("type", automation.trigger.eventType)
                    .put("filter", automation.trigger.filterJson)
                    .put("connectionId", automation.trigger.connectionId ?: JSONObject.NULL))
                .put("actions", JSONArray().apply {
                    automation.actions.forEach { action ->
                        put(JSONObject()
                            .put("id", action.id)
                            .put("connection", action.connectionId)
                            .put("method", action.method)
                            .put("body", action.bodyTemplate))
                    }
                }))
        }
    }.toString()

    private fun decode(raw: String): List<AutomationDefinition> = runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { index ->
            runCatching {
                val item = array.getJSONObject(index)
                val trigger = item.getJSONObject("trigger")
                val actionArray = item.getJSONArray("actions")
                val actions = (0 until actionArray.length()).map { actionIndex ->
                    actionArray.getJSONObject(actionIndex).let { action ->
                        AutomationAction(
                            action.getString("id"),
                            action.getString("connection"),
                            action.getString("method"),
                            action.optString("body", "{}")
                        )
                    }
                }
                val connectionValue = trigger.opt("connectionId")
                val scheduleJson = item.opt("schedule")
                val schedule = if (scheduleJson == null || scheduleJson == JSONObject.NULL) null else (scheduleJson as JSONObject).let { value ->
                    AutomationSchedule(
                        frequency = ScheduleFrequency.valueOf(value.optString("frequency", "DAILY")),
                        minute = value.optInt("minute", 0),
                        hour = value.optInt("hour", 9),
                        dayOfWeek = value.optInt("dayOfWeek", 1),
                        dayOfMonth = value.optInt("dayOfMonth", 1)
                    )
                }
                AutomationDefinition(
                    id = item.getString("id"),
                    name = item.getString("name"),
                    trigger = AutomationTrigger(
                        trigger.getString("provider"),
                        trigger.getString("type"),
                        trigger.optString("filter", "{}"),
                        if (connectionValue == null || connectionValue == JSONObject.NULL) null else connectionValue.toString()
                    ),
                    actions = actions,
                    enabled = item.optBoolean("enabled", true),
                    createdAtEpochMillis = item.getLong("created"),
                    updatedAtEpochMillis = item.getLong("updated"),
                    kind = runCatching { AutomationKind.valueOf(item.optString("kind", "EVENT")) }.getOrDefault(AutomationKind.EVENT),
                    schedule = schedule
                )
            }.getOrNull()
        }
    }.getOrDefault(emptyList())

    private companion object { const val KEY = "definitions_v1" }
}


class DefaultAutomationEngine(private val repository: AutomationRepository) : AutomationEngine {
    override fun evaluate(input: AutomationInput): List<DispatchRequest> {
        val payload = runCatching { JSONObject(input.payloadJson) }.getOrElse { JSONObject() }
        return repository.all().asSequence()
            .filter { it.enabled }
            .filter { it.trigger.providerId == input.providerId && it.trigger.eventType == input.eventType }
            .filter { it.trigger.connectionId == null || it.trigger.connectionId == input.connectionId }
            .filter { matches(it.trigger.filterJson, payload) }
            .flatMap { automation ->
                automation.actions.asSequence().map { action ->
                    val expandedBody = expandTemplate(action.bodyTemplate, input, payload)
                    DispatchRequest(
                        id = UUID.nameUUIDFromBytes(
                            (input.eventId + ":" + automation.id + ":" + action.id).toByteArray(Charsets.UTF_8)
                        ).toString(),
                        automationId = automation.id,
                        actionId = action.id,
                        connectionId = action.connectionId,
                        method = if (input.providerId in setOf("bale.bot", "telegram.bot") &&
                            action.method.equals("sendMessage", ignoreCase = true)) "sendMessage" else action.method,
                        body = expandedBody,
                        scheduledAtEpochMillis = input.receivedAtEpochMillis,
                        correlationId = input.eventId
                    )
                }
            }.toList()
    }

    private fun matches(raw: String, payload: JSONObject): Boolean {
        if (raw.isBlank() || raw == "{}") return true
        return runCatching {
            val filter = JSONObject(raw)
            val conditions = filter.optJSONArray("\$conditions")
            if (conditions != null) {
                for (index in 0 until conditions.length()) {
                    val condition = conditions.getJSONObject(index)
                    val actual = valueAtPath(payload, condition.getString("path"))
                    val expected = condition.opt("value")
                    when (condition.optString("operator", "equals")) {
                        "contains" -> if (!actual?.toString().orEmpty().contains(expected?.toString().orEmpty(), ignoreCase = true)) return false
                        "equals" -> if (actual?.toString() != expected?.toString()) return false
                        "exists" -> if (actual == null || actual == JSONObject.NULL) return false
                        else -> return false
                    }
                }
                true
            } else {
                val keys = filter.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (payload.opt(key)?.toString() != filter.opt(key)?.toString()) return false
                }
                true
            }
        }.getOrDefault(false)
    }

    private fun expandTemplate(raw: String, input: AutomationInput, payload: JSONObject): String {
        val root = JSONObject(raw)
        return expandObject(root, input, payload).toString()
    }

    private fun expandObject(source: JSONObject, input: AutomationInput, payload: JSONObject): JSONObject {
        val result = JSONObject()
        val keys = source.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            result.put(key, expandValue(source.opt(key), input, payload))
        }
        return result
    }

    private fun expandValue(value: Any?, input: AutomationInput, payload: JSONObject): Any? = when (value) {
        is JSONObject -> expandObject(value, input, payload)
        is JSONArray -> JSONArray().apply {
            for (index in 0 until value.length()) put(expandValue(value.opt(index), input, payload))
        }
        is String -> {
            val exact = Regex("""^\{\{event\.([a-zA-Z0-9_.]+)}}$""").matchEntire(value)
            if (exact != null) resolveVariable(exact.groupValues[1], input, payload) ?: ""
            else Regex("""\{\{event\.([a-zA-Z0-9_.]+)}}""").replace(value) { match ->
                resolveVariable(match.groupValues[1], input, payload)?.toString() ?: ""
            }
        }
        else -> value
    }

    private fun resolveVariable(path: String, input: AutomationInput, payload: JSONObject): Any? = when (path) {
        "id" -> input.eventId
        "provider" -> input.providerId
        "type" -> input.eventType
        "connection" -> input.connectionId.orEmpty()
        "payload" -> payload
        "scheduledAt" -> input.receivedAtEpochMillis
        else -> valueAtPath(payload, path)
    }

    private fun valueAtPath(root: JSONObject, path: String): Any? {
        var current: Any? = root
        for (part in path.split('.')) {
            val node = current
            current = when (node) {
                is JSONObject -> node.opt(part)
                is JSONArray -> part.toIntOrNull()?.let { node.opt(it) }
                else -> return null
            }
        }
        return current
    }
}
