plugins {
    java
    id("com.gradleup.shadow") version "9.6.1"
}

base {
    archivesName.set("Rally")
}

repositories {
    maven("https://repo.purpurmc.org/snapshots")
    mavenCentral()
}

dependencies {
    implementation(project(":core"))
    implementation(project(":infrastructure"))

    compileOnly("org.purpurmc.purpur:purpur-api:26.3.build.2662-stable")

    implementation("com.google.inject:guice:7.0.0")
    implementation("jakarta.inject:jakarta.inject-api:2.0.1")
}

java {
    withSourcesJar()
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

tasks {
    jar {
        enabled = false
    }

    shadowJar {
        archiveClassifier.set("")

        relocate("com.google.gson", "com.rally.libs.gson")
        relocate("com.google.inject", "com.rally.libs.guice")

        mergeServiceFiles()
    }

    build {
        dependsOn(shadowJar)
    }
}
