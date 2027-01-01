// AGP 9 compiles Kotlin itself, so the old org.jetbrains.kotlin.android plugin is not used.
// Declaring the Compose plugin here also sets the Kotlin version for the whole build.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}
