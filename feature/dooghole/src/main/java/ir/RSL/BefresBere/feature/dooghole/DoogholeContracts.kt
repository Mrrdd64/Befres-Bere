package ir.RSL.BefresBere.feature.dooghole

/** Provider-neutral input delivered by Molazem after any connection receives an event. */
enum class DoogholeInputType { TEXT, BUTTON }

enum class DoogholeOperator {
    EQUALS, NOT_EQUALS, CONTAINS, NOT_CONTAINS, STARTS_WITH, ENDS_WITH, REGEX
}

/** One independent command in the Dooghole library. It has exactly one input type. */
data class DoogholeCommand(
    val id: String,
    val name: String,
    val inputType: DoogholeInputType,
    val operator: DoogholeOperator,
    val value: String,
    val enabled: Boolean = true,
    val priority: Int = 0
) {
    init {
        require(id.isNotBlank())
        require(name.isNotBlank())
        require(value.isNotBlank())
    }
}

/** Normalized input. Provider identity is deliberately not part of matching. */
data class DoogholeInput(
    val type: DoogholeInputType,
    val value: String,
    val eventId: String,
    val receivedAtEpochMillis: Long
)

interface DoogholeRepository {
    fun all(): List<DoogholeCommand>
    fun find(id: String): DoogholeCommand?
    fun save(command: DoogholeCommand)
    fun delete(id: String)
}

fun interface DoogholeMatcher {
    fun matching(input: DoogholeInput): List<DoogholeCommand>
}
