package ir.RSL.BefresBere.feature.dooghole

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Device-local persistence, isolated from Molazem's automation and provider preferences. */
class SharedPreferencesDoogholeRepository(context: Context) : DoogholeRepository {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    @Synchronized
    override fun all(): List<DoogholeCommand> = decode(preferences.getString(KEY, "[]") ?: "[]")

    @Synchronized
    override fun find(id: String): DoogholeCommand? = all().firstOrNull { it.id == id }

    @Synchronized
    override fun save(command: DoogholeCommand) {
        preferences.edit().putString(KEY, encode(all().filterNot { it.id == command.id } + command)).apply()
    }

    @Synchronized
    override fun delete(id: String) {
        preferences.edit().putString(KEY, encode(all().filterNot { it.id == id })).apply()
    }

    private fun encode(commands: List<DoogholeCommand>) = JSONArray().apply {
        commands.forEach { command ->
            put(JSONObject()
                .put("id", command.id)
                .put("name", command.name)
                .put("inputType", command.inputType.name)
                .put("operator", command.operator.name)
                .put("value", command.value)
                .put("enabled", command.enabled)
                .put("priority", command.priority))
        }
    }.toString()

    private fun decode(raw: String): List<DoogholeCommand> = runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { index ->
            runCatching {
                val item = array.getJSONObject(index)
                DoogholeCommand(
                    id = item.getString("id"),
                    name = item.getString("name"),
                    inputType = DoogholeInputType.valueOf(item.getString("inputType")),
                    operator = DoogholeOperator.valueOf(item.getString("operator")),
                    value = item.getString("value"),
                    enabled = item.optBoolean("enabled", true),
                    priority = item.optInt("priority", 0)
                )
            }.getOrNull()
        }
    }.getOrDefault(emptyList())

    private companion object {
        const val PREFERENCES = "molazem_dooghole_library"
        const val KEY = "commands_v1"
    }
}
