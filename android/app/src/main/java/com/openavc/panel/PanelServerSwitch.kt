package com.openavc.panel

import com.openavc.panel.discovery.ServerInfo

/**
 * The system an open panel screen should switch to when it is handed a new
 * launch, or null to keep showing the one it has. A launch with no system in it
 * (the boot launch, the launcher icon) changes nothing.
 */
internal fun serverToSwitchTo(current: ServerInfo?, incoming: ServerInfo?): ServerInfo? =
    incoming?.takeIf { it != current }
