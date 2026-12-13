package ir.RSL.BefresBere.feature.molazem.dooghole

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Local persistence owned by the Dooghole submodule, not by provider integrations. */
class SharedPreferencesEmiryeRepository(context: Context) : EmiryeRepository {
    private val prefs = context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    @Synchronized
    override fun all(): List<Emirye> =
        decode(prefs.getString(KEY, "[]") ?: "[]").sortedByDescending { it.updatedAtEpochMillis }

    @Synchronized
    override fun find(id: String): Emirye? = all().firstOrNull { it.id == id }

    @Synchronized
    override fun save(emirye: Emirye) {
        val updated = all().filterNot { it.id == emirye.id } + emirye
        prefs.edit().putString(KEY, encode(updated)).apply()
    }

    @Synchronized
    override fun delete(id: String) {
        prefs.edit().putString(KEY, encode(all().filterNot { it.id == id })).apply()
    }

    private fun encode(items: List<Emirye>): String = JSONArray().apply {
        items.forEach { item ->
            put(JSONObject()
                .put("id", item.id)
                .put("name", item.name)
                .put("inputKind", item.inputKind.name)
                .put("matchMode", item.matchMode.name)
                .put("inputValue", item.inputValue)
                .put("enabled", item.enabled)
                .put("createdAt", item.createdAtEpochMillis)
                .put("updatedAt", item.updatedAtEpochMillis))
        }
    }.toString()

    private fun decode(raw: String): List<Emirye> = runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { index ->
            runCatching {
                val item = array.getJSONObject(index)
                Emirye(
                    id = item.getString("id"),
                    name = item.getString("name"),
                    inputKind = DoogholeInputKind.valueOf(item.getString("inputKind")),
                    matchMode = DoogholeMatchMode.valueOf(item.getString("matchMode")),
                    inputValue = item.getString("inputValue"),
                    enabled = item.optBoolean("enabled", true),
                    createdAtEpochMillis = item.optLong("createdAt"),
                    updatedAtEpochMillis = item.optLong("updatedAt")
                )
            }.getOrNull()
        }
    }.getOrDefault(emptyList())

    private companion object {
        const val PREFERENCES = "molazem_dooghole"
        const val KEY = "emirye_library_v1"
    }
}

/** Stateless matcher. Provider and connection metadata are deliberately ignored. */
class DefaultDoogholeEngine(private val repository: EmiryeRepository) : DoogholeEngine {
    override fun findMatches(input: DoogholeInput): List<EmiryeMatch> =
        repository.all().asSequence()
            .filter { it.enabled }
            .filter { it.inputKind == input.kind }
            .filter { matches(it, input.value) }
            .map { EmiryeMatch(it.id, it.name, input) }
            .toList()

    private fun matches(emirye: Emirye, actual: String): Boolean {
        val expected = emirye.inputValue
        return when (emirye.matchMode) {
            DoogholeMatchMode.EXACT -> actual.equals(expected, ignoreCase = true)
            DoogholeMatchMode.CONTAINS -> actual.contains(expected, ignoreCase = true)
            DoogholeMatchMode.STARTS_WITH -> actual.startsWith(expected, ignoreCase = true)
            DoogholeMatchMode.ENDS_WITH -> actual.endsWith(expected, ignoreCase = true)
        }
    }
}
