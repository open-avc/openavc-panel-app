package com.openavc.panel

import java.net.URI

/**
 * Whether a certificate error the WebView reports belongs to the panel
 * itself, the only site whose certificate the app pinned at pairing.
 *
 * A Web Page box on the panel can show a device's own web page, and most
 * devices serve theirs with a self-signed certificate. That error belongs to
 * the box: it stays blank, as it would in a browser, and the panel stays up.
 *
 * The panel itself is its own server's address (host and port) and wherever
 * the panel's page is being sent, such as the server's HTTPS port when the
 * server redirects a panel saved on its HTTP port.
 */
object PanelCertError {

    fun fromPanel(errorUrl: String?, host: String, port: Int, mainFrameUrl: String?): Boolean {
        val failed = httpsHostPort(errorUrl) ?: return false
        return failed == HostPort(bare(host), port) || failed == httpsHostPort(mainFrameUrl)
    }

    private data class HostPort(val host: String, val port: Int)

    private fun httpsHostPort(url: String?): HostPort? {
        val uri = runCatching { URI(url?.trim().orEmpty()) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        val host = uri.host ?: return null
        return HostPort(bare(host), if (uri.port != -1) uri.port else HTTPS_DEFAULT_PORT)
    }

    private fun bare(host: String): String = host.removeSurrounding("[", "]").lowercase()

    private const val HTTPS_DEFAULT_PORT = 443
}
