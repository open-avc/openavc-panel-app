package com.openavc.panel

import android.os.Build

/**
 * What the app adds to its WebView's user agent: `OpenAVCPanel/<version>
 * (Android; <make and model>)`. The system reads it to name the tablet by its
 * make and model and to show the app's version beside the panel in the
 * Programmer. The iOS app's `PanelIdentity.swift` writes the same tag.
 */
object PanelIdentity {

    /** The tag for this app on this device. */
    fun current(): String = tag(BuildConfig.VERSION_NAME, Build.MANUFACTURER, Build.MODEL)

    /**
     * The tag, in plain ASCII (a user agent is a header), with the characters
     * that would end it taken out of each part.
     */
    fun tag(version: String, manufacturer: String?, model: String?): String {
        val cleanVersion = version.filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it in ".+-" }
        return "OpenAVCPanel/$cleanVersion (Android; ${clean(deviceName(manufacturer, model))})"
    }

    /**
     * "Acme SL10": the make, written as a name when the system gives it all
     * in one case, then the model; the model alone when it already starts
     * with the make.
     */
    fun deviceName(manufacturer: String?, model: String?): String {
        val make = manufacturer.orEmpty().trim()
        val name = model.orEmpty().trim()
        if (make.isEmpty() || name.startsWith(make, ignoreCase = true)) return name
        val written = if (make == make.uppercase() || make == make.lowercase()) {
            make.lowercase().replaceFirstChar { it.uppercase() }
        } else make
        return "$written $name".trim()
    }

    private fun clean(text: String): String =
        text.filter { it in ' '..'~' && it !in "();" }.trim()
}
