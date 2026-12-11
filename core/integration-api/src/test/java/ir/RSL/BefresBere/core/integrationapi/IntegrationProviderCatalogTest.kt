package ir.RSL.BefresBere.core.integrationapi

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IntegrationProviderCatalogTest {
    @Test
    fun telegramAdvertisesOnlyImplementedInboundCapabilities() {
        val telegram = IntegrationProviderCatalog.find("telegram.bot")
            ?: error("Telegram provider must exist")
        assertTrue(IntegrationCapability.INBOUND_EVENTS in telegram.capabilities)
        assertTrue(IntegrationCapability.OUTBOUND_ACTIONS in telegram.capabilities)
        assertTrue(IntegrationCapability.OUTBOUND_MEDIA in telegram.capabilities)
        assertFalse(IntegrationCapability.INBOUND_MEDIA in telegram.capabilities)
    }

    @Test
    fun metaProvidersAdvertiseOutboundButNotWebhookInbound() {
        listOf("instagram.graph", "whatsapp.cloud").forEach { id ->
            val provider = IntegrationProviderCatalog.find(id)
                ?: error("Provider $id must exist")
            assertTrue(IntegrationCapability.OUTBOUND_ACTIONS in provider.capabilities)
            assertTrue(IntegrationCapability.OUTBOUND_MEDIA in provider.capabilities)
            assertFalse(IntegrationCapability.INBOUND_EVENTS in provider.capabilities)
            assertFalse(IntegrationCapability.INBOUND_MEDIA in provider.capabilities)
        }
    }

    @Test
    fun unimplementedProvidersDoNotClaimExecutableActions() {
        listOf("bale.bot", "email.smtp", "sms.gateway").forEach { id ->
            val provider = IntegrationProviderCatalog.find(id)
                ?: error("Provider $id must exist")
            assertTrue(provider.availability == ProviderAvailability.DEVELOPMENT_REQUIRED)
            assertFalse(IntegrationCapability.OUTBOUND_ACTIONS in provider.capabilities)
            assertFalse(IntegrationCapability.INBOUND_EVENTS in provider.capabilities)
        }
    }
}
