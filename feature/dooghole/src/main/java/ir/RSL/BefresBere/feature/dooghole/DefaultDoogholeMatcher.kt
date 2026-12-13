package ir.RSL.BefresBere.feature.dooghole

/** Matches every enabled command independently; one input may match multiple commands. */
class DefaultDoogholeMatcher(private val repository: DoogholeRepository) : DoogholeMatcher {
    override fun matching(input: DoogholeInput): List<DoogholeCommand> =
        repository.all()
            .asSequence()
            .filter { it.enabled && it.inputType == input.type }
            .filter { matches(it, input.value) }
            .sortedWith(compareByDescending<DoogholeCommand> { it.priority }.thenBy { it.name })
            .toList()

    private fun matches(command: DoogholeCommand, actual: String): Boolean {
        val expected = command.value
        return when (command.operator) {
            DoogholeOperator.EQUALS -> actual.equals(expected, ignoreCase = true)
            DoogholeOperator.NOT_EQUALS -> !actual.equals(expected, ignoreCase = true)
            DoogholeOperator.CONTAINS -> actual.contains(expected, ignoreCase = true)
            DoogholeOperator.NOT_CONTAINS -> !actual.contains(expected, ignoreCase = true)
            DoogholeOperator.STARTS_WITH -> actual.startsWith(expected, ignoreCase = true)
            DoogholeOperator.ENDS_WITH -> actual.endsWith(expected, ignoreCase = true)
            DoogholeOperator.REGEX -> runCatching { Regex(expected, RegexOption.IGNORE_CASE).containsMatchIn(actual) }
                .getOrDefault(false)
        }
    }
}
