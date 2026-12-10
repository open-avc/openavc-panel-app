package com.openavc.panel

import com.openavc.panel.discovery.ServerInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * A panel screen that is already open is handed the system chosen in
 * discovery (a scanned code, a list pick, an address typed in). It must open
 * that system rather than keep showing the one it was opened with.
 */
class PanelServerSwitchTest {

    private val old = server("Old room", "192.168.1.20")
    private val chosen = server("New room", "192.168.1.30")

    @Test
    fun aNewSystemIsOpened() {
        assertEquals(chosen, serverToSwitchTo(current = old, incoming = chosen))
    }

    @Test
    fun aLaunchCarryingNoSystemChangesNothing() {
        assertNull(serverToSwitchTo(current = old, incoming = null))
    }

    @Test
    fun theSameSystemIsNotReloaded() {
        assertNull(serverToSwitchTo(current = old, incoming = old.copy()))
    }

    private fun server(name: String, host: String) = ServerInfo(
        name = name,
        instanceId = "id-$host",
        host = host,
        port = 8080,
        version = "0.41.0",
        panelUrl = "http://$host:8080/panel",
    )
}
