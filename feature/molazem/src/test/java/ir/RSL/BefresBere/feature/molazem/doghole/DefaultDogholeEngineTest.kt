package ir.RSL.BefresBere.feature.molazem.doghole

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultDogholeEngineTest {
    private class FakeRepository(private val commands: List<DogholeCommand>) : DogholeRepository {
        override fun all() = commands
        override fun find(id: String) = commands.firstOrNull { it.id == id }
        override fun save(command: DogholeCommand) = Unit
        override fun delete(id: String) = Unit
    }

    private fun command(
        id: String,
        value: String,
        kind: DogholeInputKind = DogholeInputKind.TEXT,
        enabled: Boolean = true,
        match: DogholeTextMatch = DogholeTextMatch.CONTAINS
    ) = DogholeCommand(id, id, kind, value, match, enabled, 1L, 1L)

    @Test fun oneTextInputCanMatchSeveralIndependentCommands() {
        val engine = DefaultDogholeEngine(FakeRepository(listOf(
            command("hello", "سلام"),
            command("price", "قیمت")
        )))
        val result = engine.evaluate(DogholeInput.Text("سلام، قیمت محصول چنده؟"))
        assertEquals(listOf("hello", "price"), result.map { it.commandId })
    }

    @Test fun inputIsProviderNeutralAndOnlyUsesItsInputKind() {
        val engine = DefaultDogholeEngine(FakeRepository(listOf(
            command("text", "سلام"),
            command("button", "BTN_START", DogholeInputKind.BUTTON)
        )))
        assertEquals(listOf("text"), engine.evaluate(DogholeInput.Text("سلام")).map { it.commandId })
        assertEquals(listOf("button"), engine.evaluate(DogholeInput.Button("BTN_START")).map { it.commandId })
    }

    @Test fun disabledCommandsAreIgnored() {
        val engine = DefaultDogholeEngine(FakeRepository(listOf(command("off", "سلام", enabled = false))))
        assertTrue(engine.evaluate(DogholeInput.Text("سلام")).isEmpty())
    }

    @Test fun exactTextMatchDoesNotAcceptContainingText() {
        val engine = DefaultDogholeEngine(FakeRepository(listOf(
            command("exact", "سلام", match = DogholeTextMatch.EQUALS)
        )))
        assertTrue(engine.evaluate(DogholeInput.Text("سلام دوست من")).isEmpty())
        assertEquals(1, engine.evaluate(DogholeInput.Text("سلام")).size)
    }
}
