package ir.RSL.BefresBere.feature.molazem

import ir.RSL.BefresBere.core.orchestrationapi.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class DefaultAutomationEngineTest {
    private class FakeRepository(private val items: List<AutomationDefinition>) : AutomationRepository {
        override fun all() = items
        override fun find(id: String) = items.firstOrNull { it.id == id }
        override fun save(definition: AutomationDefinition) = Unit
        override fun delete(id: String) = Unit
    }

    private fun automation(
        enabled: Boolean = true,
        provider: String = "telegram.bot",
        connectionId: String? = null,
        filter: String = """{"chat":{"id":42}}""",
        body: String = """{"text":"{{event.id}}/{{event.type}}"}"""
    ) = AutomationDefinition(
        id = "auto-1",
        name = "test",
        trigger = AutomationTrigger(provider, "telegram.bot.message", filter, connectionId),
        actions = listOf(AutomationAction("action-1", "connection-1", "sendMessage", body)),
        enabled = enabled,
        createdAtEpochMillis = 1L,
        updatedAtEpochMillis = 1L
    )

    @Test fun matchingEventProducesDispatchRequestAndExpandsVariables() {
        val engine = DefaultAutomationEngine(FakeRepository(listOf(automation())))
        val result = engine.evaluate(AutomationInput(
            "evt-7", "telegram.bot", "telegram.bot.message",
            """{"chat":{"id":42},"text":"hello"}""", 100L
        ))
        assertEquals(1, result.size)
        assertEquals("auto-1", result.single().automationId)
        assertEquals("connection-1", result.single().connectionId)
        assertEquals("""{"text":"evt-7/telegram.bot.message"}""", result.single().body)
        assertEquals("sendMessage", result.single().method)
        assertEquals("evt-7", result.single().correlationId)
    }

    @Test fun disabledAutomationDoesNotProduceDispatch() {
        val engine = DefaultAutomationEngine(FakeRepository(listOf(automation(enabled = false))))
        assertTrue(engine.evaluate(AutomationInput(
            "evt", "telegram.bot", "telegram.bot.message",
            """{"chat":{"id":42}}""", 100L
        )).isEmpty())
    }

    @Test fun providerAndLegacyConditionMustMatch() {
        val engine = DefaultAutomationEngine(FakeRepository(listOf(automation())))
        assertTrue(engine.evaluate(AutomationInput(
            "evt", "bale.bot", "telegram.bot.message", """{"chat":{"id":42}}""", 100L
        )).isEmpty())
        assertTrue(engine.evaluate(AutomationInput(
            "evt", "telegram.bot", "telegram.bot.message", """{"chat":{"id":7}}""", 100L
        )).isEmpty())
    }

    @Test fun triggerCanBeScopedToOneConnection() {
        val engine = DefaultAutomationEngine(FakeRepository(listOf(automation(connectionId = "bot-a"))))
        val other = engine.evaluate(AutomationInput(
            "evt", "telegram.bot", "telegram.bot.message",
            """{"chat":{"id":42}}""", 100L, connectionId = "bot-b"
        ))
        val selected = engine.evaluate(AutomationInput(
            "evt", "telegram.bot", "telegram.bot.message",
            """{"chat":{"id":42}}""", 100L, connectionId = "bot-a"
        ))
        assertTrue(other.isEmpty())
        assertEquals(1, selected.size)
    }

    @Test fun nestedContainsConditionAndJsonEscapingWork() {
        val filter = "{\"\$conditions\":[{\"path\":\"chat.title\",\"operator\":\"contains\",\"value\":\"گروه\"}]}"
        val definition = automation(
            filter = filter,
            body = """{"text":"{{event.text}}"}"""
        )
        val engine = DefaultAutomationEngine(FakeRepository(listOf(definition)))
        val result = engine.evaluate(AutomationInput(
            "evt", "telegram.bot", "telegram.bot.message",
            """{"chat":{"title":"گروه فیلم‌سازی"},"text":"سلام \"دوست من\""}""", 100L
        ))
        assertEquals(1, result.size)
        assertEquals("سلام \"دوست من\"", JSONObject(result.single().body).getString("text"))
    }
}
}conditions":[{"path":"chat.title","operator":"contains","value":"گروه"}]}"""
        val definition = automation(
            filter = filter,
            body = """{"text":"{{event.text}}"}"""
        )
        val engine = DefaultAutomationEngine(FakeRepository(listOf(definition)))
        val result = engine.evaluate(AutomationInput(
            "evt", "telegram.bot", "telegram.bot.message",
            """{"chat":{"title":"گروه فیلم‌سازی"},"text":"سلام \"دوست من\""}""", 100L
        ))
        assertEquals(1, result.size)
        assertEquals("سلام \"دوست من\"", JSONObject(result.single().body).getString("text"))
    }
}
