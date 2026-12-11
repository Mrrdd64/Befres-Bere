package ir.RSL.BefresBere.feature.molazem

import ir.RSL.BefresBere.core.orchestrationapi.*
import org.junit.Assert.*
import org.junit.Test

class DefaultAutomationEngineTest {
    private class FakeRepository(private val items: List<AutomationDefinition>) : AutomationRepository {
        override fun all() = items
        override fun find(id: String) = items.firstOrNull { it.id == id }
        override fun save(definition: AutomationDefinition) = Unit
        override fun delete(id: String) = Unit
    }
    private fun automation(enabled: Boolean = true, provider: String = "telegram.bot") = AutomationDefinition(
        id = "auto-1", name = "test",
        trigger = AutomationTrigger(provider, "telegram.bot.message", """{"chat":{"id":42}}"""),
        actions = listOf(AutomationAction("action-1", "connection-1", "sendMessage", """{"text":"{{event.id}}/{{event.type}}"}""")),
        enabled = enabled, createdAtEpochMillis = 1L, updatedAtEpochMillis = 1L
    )

    @Test fun matchingEventProducesDispatchRequestAndExpandsVariables() {
        val engine = DefaultAutomationEngine(FakeRepository(listOf(automation())))
        val result = engine.evaluate(AutomationInput("evt-7", "telegram.bot", "telegram.bot.message",
            """{"chat":{"id":42},"text":"hello"}""", 100L))
        assertEquals(1, result.size)
        assertEquals("auto-1", result.single().automationId)
        assertEquals("connection-1", result.single().connectionId)
        assertEquals("""{"text":"evt-7/telegram.bot.message"}""", result.single().body)
        assertEquals("evt-7", result.single().correlationId)
    }

    @Test fun disabledAutomationDoesNotProduceDispatch() {
        val engine = DefaultAutomationEngine(FakeRepository(listOf(automation(enabled = false))))
        assertTrue(engine.evaluate(AutomationInput("evt", "telegram.bot", "telegram.bot.message",
            """{"chat":{"id":42}}""", 100L)).isEmpty())
    }

    @Test fun providerAndConditionMustMatch() {
        val engine = DefaultAutomationEngine(FakeRepository(listOf(automation())))
        assertTrue(engine.evaluate(AutomationInput("evt", "bale.bot", "telegram.bot.message",
            """{"chat":{"id":42}}""", 100L)).isEmpty())
        assertTrue(engine.evaluate(AutomationInput("evt", "telegram.bot", "telegram.bot.message",
            """{"chat":{"id":7}}""", 100L)).isEmpty())
    }
}
