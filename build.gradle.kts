// Declares the Spotless version once; each module applies the plugin without
// repeating it. The root has no sources — it only formats root-level scripts.
plugins {
    id("com.diffplug.spotless") version "8.12.0"
}

spotless {
    kotlinGradle {
        target("*.gradle.kts")
        ktlint()
    }
}
