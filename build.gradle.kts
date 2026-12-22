buildscript {
    repositories { google(); mavenCentral() }
    dependencies { classpath(libs.androidx.navigation.safe.args.gradle.plugin) }
}
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
}

// Keep this legacy script entry point, but never silently replace an existing app's signing identity.
tasks.register("createKeystore") {
    doLast {
        check(file("keystore/release.keystore").isFile) {
            "Configure the original upload keystore before building this published application's update."
        }
    }
}
