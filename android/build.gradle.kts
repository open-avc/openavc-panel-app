plugins {
    alias(libs.plugins.android.application) apply false
    // AGP builds Kotlin itself; this only sets which Kotlin it builds with.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.parcelize) apply false
}
