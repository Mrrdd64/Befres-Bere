package ir.RSL.BefresBere.feature.molazem.doghole

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** A command is evaluated independently; one incoming event may match many enabled commands. */
class DefaultDogholeEngine(private val repository: DogholeRepository) {
    fun evaluate(input: DogholeInput): List<DogholeMatch> =
        repository.all().asSequence()
            .filter { it.enabled }
            .filter { command ->
                when {
                    input is DogholeInput.Text && command.inputKind == DogholeInputKind.TEXT ->
                        if (command.textMatch == DogholeTextMatch.EQUALS)
                            input.value.trim().equals(command.inputValue.trim(), ignoreCase = true)
                        else input.value.contains(command.inputValue, ignoreCase = true)
                    input is DogholeInput.Button && command.inputKind == DogholeInputKind.BUTTON ->
                        input.value == command.inputValue
                    else -> false
                }
            }
            .map { DogholeMatch(it.id, it.name) }
            .toList()
}

class SharedPreferencesDogholeRepository(context: Context) : DogholeRepository {
    private val prefs = context.applicationContext.getSharedPreferences("molazem_doghole_library", Context.MODE_PRIVATE)

    @Synchronized override fun all(): List<DogholeCommand> = decode(prefs.getString(KEY, "[]") ?: "[]")
        .sortedByDescending { it.updatedAtEpochMillis }

    @Synchronized override fun find(id: String): DogholeCommand? = all().firstOrNull { it.id == id }

    @Synchronized override fun save(command: DogholeCommand) {
        prefs.edit().putString(KEY, encode(all().filterNot { it.id == command.id } + command)).apply()
    }

    @Synchronized override fun delete(id: String) {
        prefs.edit().putString(KEY, encode(all().filterNot { it.id == id })).apply()
    }

    private fun encode(items: List<DogholeCommand>) = JSONArray().apply {
        items.forEach { item ->
            put(JSONObject()
                .put("id", item.id)
                .put("name", item.name)
                .put("inputKind", item.inputKind.name)
                .put("inputValue", item.inputValue)
                .put("textMatch", item.textMatch.name)
                .put("enabled", item.enabled)
                .put("created", item.createdAtEpochMillis)
                .put("updated", item.updatedAtEpochMillis))
        }
    }.toString()

    private fun decode(raw: String): List<DogholeCommand> = runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { index -> runCatching {
            val item = array.getJSONObject(index)
            DogholeCommand(
                id = item.getString("id"),
                name = item.getString("name"),
                inputKind = DogholeInputKind.valueOf(item.getString("inputKind")),
                inputValue = item.getString("inputValue"),
                textMatch = runCatching { DogholeTextMatch.valueOf(item.optString("textMatch", "CONTAINS")) }.getOrDefault(DogholeTextMatch.CONTAINS),
                enabled = item.optBoolean("enabled", true),
                createdAtEpochMillis = item.optLong("created"),
                updatedAtEpochMillis = item.optLong("updated")
            )
        }.getOrNull() }
    }.getOrDefault(emptyList())

    private companion object { const val KEY = "commands_v1" }
}
