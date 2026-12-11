package com.openavc.panel

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A certificate error only takes the panel to "This system's certificate has
 * changed" when it is the panel's own: its server's address, or wherever the
 * panel's page is being sent. A device page in a Web Page box, even one on the
 * same computer as the server, is left to its box.
 */
class PanelCertErrorTest {

    private val host = "192.168.1.20"
    private val panel = "https://192.168.1.20:8443/panel"

    private fun fromPanel(errorUrl: String?, port: Int = 8443, mainFrameUrl: String? = panel) =
        PanelCertError.fromPanel(errorUrl, host, port, mainFrameUrl)

    @Test
    fun thePanelsOwnAddressIsThePanel() {
        assertTrue(fromPanel("https://192.168.1.20:8443/panel"))
        assertTrue(fromPanel("https://192.168.1.20:8443/api/status?x=1"))
    }

    @Test
    fun aDevicePageOnAnotherAddressIsNot() {
        assertFalse(fromPanel("https://192.168.1.50/device"))
    }

    @Test
    fun aDevicePageOnTheSameComputerButAnotherPortIsNot() {
        assertFalse(fromPanel("https://192.168.1.20:8097/device"))
    }

    @Test
    fun aPanelSavedOnHttpThatIsSentToTheHttpsPortIsThePanel() {
        val redirected = "https://192.168.1.20:8443/panel"
        assertTrue(fromPanel(redirected, port = 8080, mainFrameUrl = redirected))
    }

    @Test
    fun aPanelSavedOnHttpStillLeavesADevicePageToItsBox() {
        val redirected = "https://192.168.1.20:8443/panel"
        assertFalse(fromPanel("https://192.168.1.20:8097/device", port = 8080, mainFrameUrl = redirected))
        assertFalse(fromPanel("https://192.168.1.20:8097/device", port = 8080, mainFrameUrl = null))
    }

    @Test
    fun aPortLeftOutMeans443() {
        assertTrue(PanelCertError.fromPanel("https://panel.example/panel", "panel.example", 443, null))
        assertFalse(fromPanel("https://192.168.1.20/panel"))
    }

    @Test
    fun hostNamesMatchWhateverTheirCase() {
        assertTrue(PanelCertError.fromPanel("https://AV-Room.local:8443/panel", "av-room.local", 8443, null))
    }

    @Test
    fun anIpv6AddressIsComparedWithoutItsBrackets() {
        assertTrue(PanelCertError.fromPanel("https://[fd00::20]:8443/panel", "fd00::20", 8443, null))
    }

    @Test
    fun noAddressOrAnUnreadableOneIsNotThePanel() {
        assertFalse(fromPanel(null))
        assertFalse(fromPanel(""))
        assertFalse(fromPanel("not a url at all"))
        assertFalse(fromPanel("http://192.168.1.20:8443/panel"))
    }
}
