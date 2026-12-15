package com.openavc.panel

import android.content.Context
import android.webkit.CookieManager
import com.openavc.panel.discovery.CertTrustStore
import com.openavc.panel.discovery.ServerInfo

/**
 * A panel paired again with the same system at a new address keeps its
 * approval, instead of showing the waiting screen until the Programmer
 * approves it a second time.
 *
 * The approval is a cookie the system set for the address the panel opened it
 * at (`openavc_panel_<instance id>`), and a WebView sends a cookie only to the
 * address it came from. When the system the panel is paired with is the one it
 * was paired with before (the same instance id) at another address, the cookie
 * is copied to the new address before the panel opens it.
 *
 * Only to an address that is the same system and no less safe: plain HTTP to
 * plain HTTP, where the approval crosses the network as readable text either
 * way; or HTTPS where the new address presented the very certificate pinned
 * for the old one, which only that system can do. The iOS app's
 * `ApprovalCarry.swift` follows the same rule.
 */
object ApprovalCarry {

    /** How long the system's own approval cookie lasts, re-issued on use. */
    const val COOKIE_MAX_AGE_SECONDS = 34_560_000

    /** The approval cookie's name, as the system names it. */
    fun cookieName(instanceId: String): String =
        "openavc_panel_" + instanceId.filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' }

    /**
     * Whether the approval held for [previous] may go with the panel to [next].
     * [previousPin] and [nextPin] are the certificates pinned for each address
     * (DER), null where none is.
     */
    fun carries(
        previous: ServerInfo?,
        next: ServerInfo,
        previousPin: ByteArray?,
        nextPin: ByteArray?,
    ): Boolean {
        if (previous == null || next.instanceId.isEmpty()) return false
        if (previous.instanceId != next.instanceId) return false
        if (previous.host.equals(next.host, ignoreCase = true)) return false
        if (next.scheme == "https") {
            return previousPin != null && nextPin != null && previousPin.contentEquals(nextPin)
        }
        return previous.scheme == "http"
    }

    /** The value of cookie [name] in a `Cookie` header's text, if it is there. */
    fun cookieValue(header: String?, name: String): String? =
        header.orEmpty().split(';')
            .map { it.trim() }
            .firstOrNull { it.startsWith("$name=") }
            ?.substringAfter('=')
            ?.takeIf { it.isNotEmpty() }

    /** The approval cookie [value] as [next] would have set it. */
    fun setCookieText(value: String, next: ServerInfo): String {
        val secure = if (next.scheme == "https") "; Secure" else ""
        return "${cookieName(next.instanceId)}=$value; Max-Age=$COOKIE_MAX_AGE_SECONDS; " +
            "Path=/; HttpOnly; SameSite=Lax$secure"
    }

    /** Copies the approval to [next] when [carries] allows it. */
    fun carry(context: Context, previous: ServerInfo?, next: ServerInfo) {
        if (previous == null) return
        val trust = CertTrustStore(context)
        if (!carries(previous, next, pinned(previous, trust), pinned(next, trust))) return
        val cookies = CookieManager.getInstance()
        val value = cookieValue(cookies.getCookie(origin(previous)), cookieName(previous.instanceId))
            ?: return
        cookies.setCookie(origin(next), setCookieText(value, next))
        cookies.flush()
    }

    private fun origin(server: ServerInfo): String = "${server.scheme}://${server.host}:${server.port}/"

    /** The certificate pinned for [server]'s own address, as DER. */
    private fun pinned(server: ServerInfo, trust: CertTrustStore): ByteArray? {
        if (server.scheme != "https") return null
        return trust.lookup(null, CertTrustStore.hostPortKey(server.host, server.port))?.encoded
    }
}
