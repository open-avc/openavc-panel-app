package com.openavc.panel.kiosk

import android.content.Intent
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The boot launch must bring the panel already open to the front, never stack
 * a second one on it. Android sends both LOCKED_BOOT_COMPLETED and
 * BOOT_COMPLETED, and sends them again when an app that was force-stopped is
 * next opened; each launch with only NEW_TASK added another panel screen.
 */
class BootLaunchTest {

    @Test
    fun startsInItsOwnTask() {
        assertTrue((BootReceiver.LAUNCH_FLAGS and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
    }

    @Test
    fun reusesThePanelAlreadyOpen() {
        assertTrue((BootReceiver.LAUNCH_FLAGS and Intent.FLAG_ACTIVITY_CLEAR_TOP) != 0)
        assertTrue((BootReceiver.LAUNCH_FLAGS and Intent.FLAG_ACTIVITY_SINGLE_TOP) != 0)
    }
}
