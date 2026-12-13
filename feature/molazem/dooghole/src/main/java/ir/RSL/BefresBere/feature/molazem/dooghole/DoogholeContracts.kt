package ir.RSL.BefresBere.feature.molazem.dooghole

/** The kind of normalized input an independent Emirye listens for. */
enum class DoogholeInputKind { TEXT, BUTTON }

/** Matching is intentionally provider-agnostic: provider identity is metadata, never a filter. */
enum class DoogholeMatchMode { EXACT, CONTAINS, STARTS_WITH, ENDS_WITH }

/** One independent library entry. Execution/action configuration is added in a later phase. */
data class Emirye(
    val id: String,
    val name: String,
    val inputKind: DoogholeInputKind,
    val matchMode: DoogholeMatchMode,
    val inputValue: String,
    val enabled: Boolean = true,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long
) {
    init {
        require(id.isNotBlank())
        require(name.isNotBlank())
        require(inputValue.isNotBlank())
    }
}

/** Unified input passed by Molazem regardless of Telegram, Bale, website, or another provider. */
data class DoogholeInput(
    val kind: DoogholeInputKind,
    val value: String,
    val receivedAtEpochMillis: Long,
    /** Informational only. It must not affect Emirye matching. */
    val sourceProviderId: String? = null,
    val sourceConnectionId: String? = null
)

interface EmiryeRepository {
    fun all(): List<Emirye>
    fun find(id: String): Emirye?
    fun save(emirye: Emirye)
    fun delete(id: String)
}

data class EmiryeMatch(
    val emiryeId: String,
    val emiryeName: String,
    val input: DoogholeInput
)

interface DoogholeEngine {
    /** Returns every enabled matching Emirye; one input may match multiple entries. */
    fun findMatches(input: DoogholeInput): List<EmiryeMatch>
}
