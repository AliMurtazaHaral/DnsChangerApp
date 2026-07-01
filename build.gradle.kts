buildscript {
    repositories {
        google()
    }
    dependencies {
        classpath(libs.androidx.navigation.safe.args.gradle.plugin)
    }
}// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
}

tasks.register("createKeystore") {
    doLast {
        val keystoreDir = file("${rootProject.projectDir}/keystore")
        val keystorePath = File(keystoreDir, "release.keystore")
        if (keystorePath.exists()) {
            println("Keystore already exists at ${keystorePath.absolutePath}")
            return@doLast
        }
        keystoreDir.mkdirs()
        val javaHome = System.getProperty("java.home")
        val keytool = File(javaHome, "bin/keytool.exe").takeIf { it.exists() }
            ?: File(javaHome, "bin/keytool")
        if (!keytool.exists()) {
            throw GradleException("keytool not found at ${keytool.absolutePath}. Ensure JAVA_HOME is set to a JDK.")
        }
        exec {
            commandLine(
                keytool.absolutePath,
                "-genkeypair", "-v",
                "-keystore", keystorePath.absolutePath,
                "-alias", "protexb",
                "-keyalg", "RSA", "-keysize", "2048", "-validity", "10000",
                "-storepass", "protexbrelease", "-keypass", "protexbrelease",
                "-dname", "CN=Protex B, OU=Mobile, O=Protex, L=City, ST=State, C=US"
            )
        }
        println("Keystore created at ${keystorePath.absolutePath}")
    }
}