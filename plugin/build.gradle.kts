plugins {
    java
    id("com.gradleup.shadow") version "9.6.1"
    id("com.diffplug.spotless")
}

base {
    archivesName.set("Rally")
}

dependencies {
    implementation(project(":core"))
    implementation(project(":infrastructure"))

    compileOnly("org.purpurmc.purpur:purpur-api:26.3.build.2662-stable")

    implementation("com.google.inject:guice:7.0.0")
    implementation("jakarta.inject:jakarta.inject-api:2.0.1")

    testImplementation("org.junit.jupiter:junit-jupiter:6.1.3")
    testImplementation("org.assertj:assertj-core:3.27.6")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:6.1.3")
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

tasks {
    jar {
        enabled = false
    }

    test {
        useJUnitPlatform()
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
