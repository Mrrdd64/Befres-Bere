package ir.RSL.BefresBere.core.moduleapi

import androidx.compose.runtime.Composable

/**
 * Stable contract implemented by every feature module shipped inside a product APK.
 *
 * Keep this API small and backward-compatible: product forks may contain independently
 * developed modules that all compile against this shared contract.
 */
data class ModuleMetadata(
    val id: String,
    val version: String,
    val title: String,
    val description: String = "",
    val dependencies: Set<String> = emptySet(),
    val enabledByDefault: Boolean = true
) {
    init {
        require(ID_PATTERN.matches(id)) {
            "Module id must use lowercase dot-separated identifiers: $id"
        }
        require(version.isNotBlank()) { "Module version must not be blank: $id" }
        require(title.isNotBlank()) { "Module title must not be blank: $id" }
        require(id !in dependencies) { "A module cannot depend on itself: $id" }
    }

    private companion object {
        val ID_PATTERN = Regex("[a-z][a-z0-9]*(\\.[a-z][a-z0-9]*)*")
    }
}

interface AppModule {
    val metadata: ModuleMetadata

    @Composable
    fun Content()
}