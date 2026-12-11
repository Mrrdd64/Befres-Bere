package ir.RSL.BefresBere.core.moduleruntime

import ir.RSL.BefresBere.core.moduleapi.AppModule

/**
 * Immutable catalog of modules compiled into the current application product.
 *
 * The catalog validates module identity and dependency integrity once, then resolves
 * enabled modules in dependency-safe order. It does not download or load executable code.
 */
class ModuleCatalog(modules: Collection<AppModule>) {
    private val modulesById: Map<String, AppModule>

    init {
        val indexed = linkedMapOf<String, AppModule>()
        modules.forEach { module ->
            val id = module.metadata.id
            require(indexed.put(id, module) == null) {
                "Duplicate module id: $id"
            }
        }
        modulesById = indexed

        modulesById.values.forEach { module ->
            val missing = module.metadata.dependencies - modulesById.keys
            require(missing.isEmpty()) {
                "Module ${module.metadata.id} has missing dependencies: ${missing.joinToString()}"
            }
        }

        // Validate the complete graph at construction time, not when a screen is opened.
        topologicalOrder(modulesById.keys)
    }

    val allModules: List<AppModule>
        get() = modulesById.values.toList()

    val defaultEnabledIds: Set<String>
        get() = modulesById.values
            .filter { it.metadata.enabledByDefault }
            .mapTo(linkedSetOf()) { it.metadata.id }

    /**
     * Returns enabled modules plus their required dependencies.
     * Unknown ids are rejected to catch stale or misspelled product configuration.
     */
    fun resolveEnabled(requestedIds: Set<String>): List<AppModule> {
        val unknown = requestedIds - modulesById.keys
        require(unknown.isEmpty()) {
            "Unknown enabled module ids: ${unknown.joinToString()}"
        }

        val resolvedIds = linkedSetOf<String>()
        fun include(id: String) {
            if (!resolvedIds.add(id)) return
            modulesById.getValue(id).metadata.dependencies.forEach(::include)
        }
        requestedIds.forEach(::include)

        return topologicalOrder(resolvedIds).map(modulesById::getValue)
    }

    private fun topologicalOrder(ids: Collection<String>): List<String> {
        val visited = mutableSetOf<String>()
        val visiting = mutableSetOf<String>()
        val result = mutableListOf<String>()

        fun visit(id: String) {
            if (id in visited) return
            check(visiting.add(id)) { "Circular module dependency detected at: $id" }
            modulesById.getValue(id).metadata.dependencies.forEach(::visit)
            visiting.remove(id)
            visited.add(id)
            if (id in ids) result += id
        }

        ids.forEach(::visit)
        return result
    }
}