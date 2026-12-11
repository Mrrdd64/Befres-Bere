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
    fun emailAdvertisesSmtpAndImapWithoutClaimingMediaSupport() {
        val email = IntegrationProviderCatalog.find("email.smtp")
            ?: error("Email provider must exist")
        assertTrue(email.availability == ProviderAvailability.CONFIGURATION_REQUIRED)
        assertTrue(IntegrationCapability.OUTBOUND_ACTIONS in email.capabilities)
        assertTrue(IntegrationCapability.INBOUND_EVENTS in email.capabilities)
        assertTrue(IntegrationCapability.POLLING in email.capabilities)
        assertFalse(IntegrationCapability.INBOUND_MEDIA in email.capabilities)
        assertFalse(IntegrationCapability.OUTBOUND_MEDIA in email.capabilities)
    }

    @Test
    fun websiteRestSupportsOutboundAndCursorPolling() {
        val website = IntegrationProviderCatalog.find("website.rest")
            ?: error("Website provider must exist")
        assertTrue(IntegrationCapability.OUTBOUND_ACTIONS in website.capabilities)
        assertTrue(IntegrationCapability.INBOUND_EVENTS in website.capabilities)
        assertTrue(IntegrationCapability.POLLING in website.capabilities)
        assertFalse(IntegrationCapability.INBOUND_MEDIA in website.capabilities)
    }

    @Test
    fun smsGatewayUsesConfigurableOutboundRestWithoutClaimingInbound() {
        val sms = IntegrationProviderCatalog.find("sms.gateway")
            ?: error("SMS provider must exist")
        assertTrue(sms.availability == ProviderAvailability.CONFIGURATION_REQUIRED)
        assertTrue(IntegrationCapability.OUTBOUND_ACTIONS in sms.capabilities)
        assertFalse(IntegrationCapability.INBOUND_EVENTS in sms.capabilities)
    }

    @Test
    fun baleUsesVerifiedBotApiCapabilities() {
        val bale = IntegrationProviderCatalog.find("bale.bot")
            ?: error("Bale provider must exist")
        assertTrue(bale.availability == ProviderAvailability.READY)
        assertTrue(IntegrationCapability.OUTBOUND_ACTIONS in bale.capabilities)
        assertTrue(IntegrationCapability.OUTBOUND_MEDIA in bale.capabilities)
        assertTrue(IntegrationCapability.INBOUND_EVENTS in bale.capabilities)
        assertTrue(IntegrationCapability.POLLING in bale.capabilities)
        assertFalse(IntegrationCapability.INBOUND_MEDIA in bale.capabilities)
    }
}
