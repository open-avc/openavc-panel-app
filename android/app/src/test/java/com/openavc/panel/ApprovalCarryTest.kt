package com.openavc.panel

import com.openavc.panel.discovery.ServerInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mirrors `ApprovalCarryTests.swift` case for case. */
class ApprovalCarryTest {

    private val pin = byteArrayOf(0x30, 0x82.toByte(), 0x01, 0x0a)
    private val otherPin = byteArrayOf(0x30, 0x82.toByte(), 0x02, 0x0b)

    private fun server(
        host: String,
        port: Int = 8080,
        scheme: String = "http",
        instanceId: String = "1a2b-3c4d",
    ) = ServerInfo(
        name = "Lobby", instanceId = instanceId, host = host, port = port, version = "0.42.0",
        panelUrl = "$scheme://$host:$port/panel", scheme = scheme,
    )

    @Test
    fun the_cookie_is_named_as_the_system_names_it() {
        assertEquals("openavc_panel_1a2b3c4d", ApprovalCarry.cookieName("1a2b-3c4d_é"))
    }

    @Test
    fun plain_http_to_plain_http_carries_for_the_same_system() {
        assertTrue(ApprovalCarry.carries(server("10.0.0.5"), server("10.0.0.9"), null, null))
    }

    @Test
    fun https_carries_only_when_the_new_address_shows_the_same_certificate() {
        val old = server("10.0.0.5", 8443, "https")
        val new = server("10.0.0.9", 8443, "https")
        assertTrue(ApprovalCarry.carries(old, new, pin, pin.copyOf()))
        assertFalse(ApprovalCarry.carries(old, new, pin, otherPin))
        assertFalse(ApprovalCarry.carries(old, new, null, pin))
    }

    @Test
    fun nothing_carries_from_plain_http_to_https_or_back() {
        assertFalse(ApprovalCarry.carries(server("10.0.0.5"), server("10.0.0.9", 8443, "https"), null, pin))
        assertFalse(ApprovalCarry.carries(server("10.0.0.5", 8443, "https"), server("10.0.0.9"), pin, null))
    }

    @Test
    fun nothing_carries_to_another_system_the_same_address_or_from_nothing() {
        val old = server("10.0.0.5")
        assertFalse(ApprovalCarry.carries(old, server("10.0.0.9", instanceId = "9f9f"), null, null))
        assertFalse(
            ApprovalCarry.carries(server("10.0.0.5", instanceId = ""), server("10.0.0.9", instanceId = ""), null, null)
        )
        assertFalse(ApprovalCarry.carries(old, server("10.0.0.5", port = 9090), null, null))
        assertFalse(ApprovalCarry.carries(null, server("10.0.0.9"), null, null))
    }

    @Test
    fun the_copy_is_the_cookie_the_system_would_have_set() {
        assertEquals(
            "openavc_panel_1a2b3c4d=pd_abc.secret; Max-Age=34560000; Path=/; HttpOnly; SameSite=Lax; Secure",
            ApprovalCarry.setCookieText("pd_abc.secret", server("10.0.0.9", 8443, "https")),
        )
        assertEquals(
            "openavc_panel_1a2b3c4d=pd_abc.secret; Max-Age=34560000; Path=/; HttpOnly; SameSite=Lax",
            ApprovalCarry.setCookieText("pd_abc.secret", server("10.0.0.9")),
        )
    }

    @Test
    fun the_held_cookie_is_read_from_the_old_address_s_cookies() {
        val header = "openavc_panel_9f9f=pd_x.other; openavc_panel_1a2b3c4d=pd_old.secret; theme=dark"
        assertEquals("pd_old.secret", ApprovalCarry.cookieValue(header, "openavc_panel_1a2b3c4d"))
        assertNull(ApprovalCarry.cookieValue("theme=dark", "openavc_panel_1a2b3c4d"))
        assertNull(ApprovalCarry.cookieValue(null, "openavc_panel_1a2b3c4d"))
    }

    @Test
    fun the_user_agent_tag_names_the_app_and_the_device() {
        assertEquals(
            "OpenAVCPanel/0.2.4 (Android; Acme SL10)",
            PanelIdentity.tag("0.2.4", "ACME", "SL10"),
        )
        assertEquals(
            "OpenAVCPanel/0.2.4 (Android; Acme Slate Pro)",
            PanelIdentity.tag("0.2.4", "Acme", "Slate Pro"),
        )
        assertEquals(
            "OpenAVCPanel/0.2.4 (Android; Acme AC-X200)",
            PanelIdentity.tag("0.2.4", "acme", "AC-X200"),
        )
        assertEquals(
            "OpenAVCPanel/0.24 (Android; Acme Tabx)",
            PanelIdentity.tag("0.2 (4)", "Acme", "Acme Tab;(x)"),
        )
    }

    @Test
    fun the_user_agent_tag_is_plain_ascii() {
        assertEquals(
            "OpenAVCPanel/0.2.4 (Android; Acm Slate)",
            PanelIdentity.tag("0.2.4\u03b2", "Acm\u00e9", "Slate \u00b2"),
        )
    }
}
