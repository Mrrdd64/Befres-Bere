package ir.RSL.BefresBere.feature.molazem.doghole

/** Provider-neutral input kinds understood by the Doghole library. */
enum class DogholeInputKind { TEXT, BUTTON }

enum class DogholeTextMatch { CONTAINS, EQUALS }

data class DogholeCommand(
    val id: String,
    val name: String,
    val inputKind: DogholeInputKind,
    /** Text phrase or button payload/id; one value per command in this first stage. */
    val inputValue: String,
    val textMatch: DogholeTextMatch = DogholeTextMatch.CONTAINS,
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

sealed interface DogholeInput {
    data class Text(val value: String) : DogholeInput
    data class Button(val value: String) : DogholeInput
}

interface DogholeRepository {
    fun all(): List<DogholeCommand>
    fun find(id: String): DogholeCommand?
    fun save(command: DogholeCommand)
    fun delete(id: String)
}

data class DogholeMatch(
    val commandId: String,
    val commandName: String
)
