# Rules for R8, which shrinks and obfuscates the release build.
# See https://developer.android.com/build/shrink-code for reference.
#
# Most of what Android reaches by name needs no rule here: the build keeps
# every class the manifest declares, the default rules keep a Parcelable's
# CREATOR, and CameraX and ML Kit ship their own rules.

# The device-admin receiver is also named outside the app, in the device-owner
# provisioning command (adb shell dpm set-device-owner
# com.openavc.panel/.kiosk.AdminReceiver) and in an Android Enterprise
# provisioning QR code. Kept by name here so that never depends on the manifest.
-keep class com.openavc.panel.kiosk.AdminReceiver
