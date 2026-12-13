package ir.RSL.BefresBere.feature.molazem.dooghole

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultDoogholeEngineTest {
    private class FakeRepository(private val entries: List<Emirye>) : EmiryeRepository {
        override fun all() = entries
        override fun find(id: String) = entries.firstOrNull { it.id == id }
        override fun save(emirye: Emirye) = Unit
        override fun delete(id: String) = Unit
    }

    private fun entry(
        id: String,
        value: String,
        kind: DoogholeInputKind = DoogholeInputKind.TEXT,
        mode: DoogholeMatchMode = DoogholeMatchMode.CONTAINS,
        enabled: Boolean = true
    ) = Emirye(id, id, kind, mode, value, enabled, 1L, 1L)

    @Test fun oneInputCanMatchSeveralIndependentEmirye() {
        val engine = DefaultDoogholeEngine(FakeRepository(listOf(
            entry("hello", "سلام"),
            entry("price", "قیمت")
        )))
        val result = engine.findMatches(DoogholeInput(
            DoogholeInputKind.TEXT, "سلام، قیمت محصول چنده؟", 10L, "bale.bot"
        ))
        assertEquals(listOf("hello", "price"), result.map { it.emiryeId })
    }

    @Test fun providerDoesNotAffectMatching() {
        val engine = DefaultDoogholeEngine(FakeRepository(listOf(entry("hello", "سلام"))))
        val bale = engine.findMatches(DoogholeInput(DoogholeInputKind.TEXT, "سلام", 10L, "bale.bot"))
        val telegram = engine.findMatches(DoogholeInput(DoogholeInputKind.TEXT, "سلام", 10L, "telegram.bot"))
        val website = engine.findMatches(DoogholeInput(DoogholeInputKind.TEXT, "سلام", 10L, "website.rest"))
        assertEquals(1, bale.size)
        assertEquals(1, telegram.size)
        assertEquals(1, website.size)
    }

    @Test fun disabledAndDifferentInputKindAreIgnored() {
        val engine = DefaultDoogholeEngine(FakeRepository(listOf(
            entry("disabled", "سلام", enabled = false),
            entry("button", "سلام", kind = DoogholeInputKind.BUTTON)
        )))
        assertTrue(engine.findMatches(DoogholeInput(DoogholeInputKind.TEXT, "سلام", 10L)).isEmpty())
    }

    @Test fun buttonInputAndExactMatchAreSupported() {
        val engine = DefaultDoogholeEngine(FakeRepository(listOf(
            entry("confirm", "confirm_order", DoogholeInputKind.BUTTON, DoogholeMatchMode.EXACT)
        )))
        val result = engine.findMatches(DoogholeInput(DoogholeInputKind.BUTTON, "confirm_order", 10L))
        assertEquals("confirm", result.single().emiryeId)
    }

    @Test fun matchingIsCaseInsensitiveForLatinText() {
        val engine = DefaultDoogholeEngine(FakeRepository(listOf(
            entry("start", "HELLO", mode = DoogholeMatchMode.STARTS_WITH)
        )))
        assertEquals(1, engine.findMatches(DoogholeInput(DoogholeInputKind.TEXT, "hello there", 10L)).size)
    }
}
