plugins {
    java
}

base {
    archivesName.set("RallyCore")
}

repositories {
    maven("https://repo.purpurmc.org/snapshots")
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
