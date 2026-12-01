package com.remotwrt.bot.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EndpointSelectorTest {

    private val allUrls = mapOf(
        EndpointType.LOCAL to "http://192.168.1.1",
        EndpointType.TAILSCALE to "http://100.64.0.1",
        EndpointType.CLOUDFLARE to "https://router.my.id"
    )

    @Test
    fun `selectBestEndpoint prefers LOCAL when all endpoints are online`() {
        val statuses = mapOf(
            EndpointType.LOCAL to EndpointProbeStatus.ONLINE,
            EndpointType.TAILSCALE to EndpointProbeStatus.ONLINE,
            EndpointType.CLOUDFLARE to EndpointProbeStatus.ONLINE
        )

        assertEquals(EndpointType.LOCAL, EndpointSelector.selectBestEndpoint(statuses, allUrls))
        assertEquals(
            listOf(EndpointType.LOCAL, EndpointType.TAILSCALE, EndpointType.CLOUDFLARE),
            EndpointSelector.prioritizedOnlineEndpoints(statuses, allUrls)
        )
    }

    @Test
    fun `selectBestEndpoint falls back to TAILSCALE then CLOUDFLARE`() {
        val tailscaleAndCf = mapOf(
            EndpointType.LOCAL to EndpointProbeStatus.OFFLINE,
            EndpointType.TAILSCALE to EndpointProbeStatus.ONLINE,
            EndpointType.CLOUDFLARE to EndpointProbeStatus.ONLINE
        )
        assertEquals(EndpointType.TAILSCALE, EndpointSelector.selectBestEndpoint(tailscaleAndCf, allUrls))

        val cfOnly = mapOf(
            EndpointType.LOCAL to EndpointProbeStatus.OFFLINE,
            EndpointType.TAILSCALE to EndpointProbeStatus.OFFLINE,
            EndpointType.CLOUDFLARE to EndpointProbeStatus.ONLINE
        )
        assertEquals(EndpointType.CLOUDFLARE, EndpointSelector.selectBestEndpoint(cfOnly, allUrls))
    }

    @Test
    fun `selectBestEndpoint returns null when all endpoints are offline`() {
        val allOffline = mapOf(
            EndpointType.LOCAL to EndpointProbeStatus.OFFLINE,
            EndpointType.TAILSCALE to EndpointProbeStatus.OFFLINE,
            EndpointType.CLOUDFLARE to EndpointProbeStatus.OFFLINE
        )

        assertNull(EndpointSelector.selectBestEndpoint(allOffline, allUrls))
        assertFalse(
            EndpointSelector.shouldSwitch(
                best = null,
                currentActive = EndpointType.LOCAL,
                bestUrl = "",
                persistedBaseUrl = "http://192.168.1.1",
                hasCookie = true
            )
        )
    }

    @Test
    fun `shouldSwitch avoids redundant reauth when active endpoint remains best`() {
        assertFalse(
            EndpointSelector.shouldSwitch(
                best = EndpointType.LOCAL,
                currentActive = EndpointType.LOCAL,
                bestUrl = "http://192.168.1.1/",
                persistedBaseUrl = "http://192.168.1.1",
                hasCookie = true,
                forceReconnect = false
            )
        )
    }

    @Test
    fun `shouldSwitch triggers when better priority comes online or url changed or forced`() {
        assertTrue(
            EndpointSelector.shouldSwitch(
                best = EndpointType.LOCAL,
                currentActive = EndpointType.CLOUDFLARE,
                bestUrl = "http://192.168.1.1",
                persistedBaseUrl = "https://router.my.id",
                hasCookie = true
            )
        )
        assertTrue(
            EndpointSelector.shouldSwitch(
                best = EndpointType.LOCAL,
                currentActive = EndpointType.LOCAL,
                bestUrl = "http://192.168.1.2",
                persistedBaseUrl = "http://192.168.1.1",
                hasCookie = true
            )
        )
        assertTrue(
            EndpointSelector.shouldSwitch(
                best = EndpointType.LOCAL,
                currentActive = EndpointType.LOCAL,
                bestUrl = "http://192.168.1.1",
                persistedBaseUrl = "http://192.168.1.1",
                hasCookie = false
            )
        )
        assertTrue(
            EndpointSelector.shouldSwitch(
                best = EndpointType.LOCAL,
                currentActive = EndpointType.LOCAL,
                bestUrl = "http://192.168.1.1",
                persistedBaseUrl = "http://192.168.1.1",
                hasCookie = true,
                forceReconnect = true
            )
        )
    }

    @Test
    fun `selectBestEndpoint skips endpoints with invalid or blank urls`() {
        val statuses = mapOf(
            EndpointType.LOCAL to EndpointProbeStatus.ONLINE,
            EndpointType.TAILSCALE to EndpointProbeStatus.ONLINE,
            EndpointType.CLOUDFLARE to EndpointProbeStatus.ONLINE
        )
        val partialUrls = mapOf(
            EndpointType.LOCAL to "",
            EndpointType.TAILSCALE to "not-a-url",
            EndpointType.CLOUDFLARE to "https://router.my.id"
        )

        assertEquals(EndpointType.CLOUDFLARE, EndpointSelector.selectBestEndpoint(statuses, partialUrls))
    }
}
