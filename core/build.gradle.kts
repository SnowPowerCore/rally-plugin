plugins {
    java
    id("com.diffplug.spotless")
}

base {
    archivesName.set("RallyCore")
}

dependencies {
    // Purpur API (26.3 stable) — includes Bukkit, Spigot and Paper APIs.
    compileOnly("org.purpurmc.purpur:purpur-api:26.3.build.2662-stable")
}

java {
    withSourcesJar()
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(25)
}

// AOSP style keeps the repo's 4-space indentation; `check` runs spotlessCheck.
spotless {
    java {
        googleJavaFormat().aosp()
        importOrder()
        removeUnusedImports()
        formatAnnotations()
    }
    kotlinGradle {
        target("*.gradle.kts")
        ktlint()
    }
}
