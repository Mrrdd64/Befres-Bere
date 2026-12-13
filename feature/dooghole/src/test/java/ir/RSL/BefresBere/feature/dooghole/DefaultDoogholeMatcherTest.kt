package ir.RSL.BefresBere.feature.dooghole

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultDoogholeMatcherTest {
    private class MemoryRepository(private val commands: List<DoogholeCommand>) : DoogholeRepository {
        override fun all() = commands
        override fun find(id: String) = commands.firstOrNull { it.id == id }
        override fun save(command: DoogholeCommand) = Unit
        override fun delete(id: String) = Unit
    }

    private fun command(id: String, value: String, enabled: Boolean = true) = DoogholeCommand(
        id, id, DoogholeInputType.TEXT, DoogholeOperator.CONTAINS, value, enabled
    )

    @Test fun oneInputCanMatchMultipleIndependentCommands() {
        val matcher = DefaultDoogholeMatcher(MemoryRepository(listOf(
            command("hello", "سلام"),
            command("price", "قیمت"),
            command("disabled", "سلام", enabled = false)
        )))
        val result = matcher.matching(DoogholeInput(
            DoogholeInputType.TEXT, "سلام، قیمت محصول چنده؟", "event-1", 1L
        ))
        assertEquals(listOf("hello", "price"), result.map { it.id })
    }

    @Test fun providerIsNotRequiredForMatching() {
        val matcher = DefaultDoogholeMatcher(MemoryRepository(listOf(command("hello", "سلام"))))
        assertEquals(1, matcher.matching(DoogholeInput(
            DoogholeInputType.TEXT, "سلام", "event-from-any-provider", 1L
        )).size)
    }

    @Test fun buttonAndTextInputsAreDifferentTypes() {
        val matcher = DefaultDoogholeMatcher(MemoryRepository(listOf(
            DoogholeCommand("button", "button", DoogholeInputType.BUTTON, DoogholeOperator.EQUALS, "confirm")
        )))
        assertTrue(matcher.matching(DoogholeInput(
            DoogholeInputType.TEXT, "confirm", "event-1", 1L
        )).isEmpty())
    }
}
