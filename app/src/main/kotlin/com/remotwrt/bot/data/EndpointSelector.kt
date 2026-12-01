package com.remotwrt.bot.data

enum class EndpointProbeStatus {
    CHECKING,
    ONLINE,
    OFFLINE
}

object EndpointSelector {

    /**
     * Returns all online endpoints ordered by [EndpointType.AUTO_PRIORITY]
     * (LOCAL > TAILSCALE > CLOUDFLARE), filtered to entries with a valid HTTP(S) URL.
     */
    fun prioritizedOnlineEndpoints(
        statuses: Map<EndpointType, EndpointProbeStatus>,
        urls: Map<EndpointType, String>
    ): List<EndpointType> = EndpointType.AUTO_PRIORITY.filter { type ->
        statuses[type] == EndpointProbeStatus.ONLINE && isValidHttpUrl(urls[type].orEmpty())
    }

    /**
     * Returns the highest-priority online endpoint (LOCAL > TAILSCALE > CLOUDFLARE),
     * or null if no endpoint is online with a valid URL.
     */
    fun selectBestEndpoint(
        statuses: Map<EndpointType, EndpointProbeStatus>,
        urls: Map<EndpointType, String>
    ): EndpointType? = prioritizedOnlineEndpoints(statuses, urls).firstOrNull()

    /**
     * Decides whether an authentication/switch is needed after probes complete.
     *
     * - Returns false if [best] is null (all offline: keep existing active state intact).
     * - Returns true if [forceReconnect] is true (explicit Save & Connect).
     * - Returns true if [best] differs from [currentActive].
     * - Returns false if [best] == [currentActive], URL is unchanged, and a cookie exists
     *   (avoids redundant re-authentication on repeated refreshes).
     */
    fun shouldSwitch(
        best: EndpointType?,
        currentActive: EndpointType,
        bestUrl: String,
        persistedBaseUrl: String,
        hasCookie: Boolean,
        forceReconnect: Boolean = false
    ): Boolean {
        if (best == null) return false
        if (forceReconnect) return true
        if (best != currentActive) return true
        return normalizeEndpointUrl(bestUrl) != normalizeEndpointUrl(persistedBaseUrl) || !hasCookie
    }
}
