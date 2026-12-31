plugins {
    java
    `java-library`
    id("com.diffplug.spotless")
}

dependencies {
    implementation(project(":core"))

    compileOnly("org.purpurmc.purpur:purpur-api:26.3.build.2662-stable")

    api("com.google.code.gson:gson:2.13.2")
    api("jakarta.inject:jakarta.inject-api:2.0.1")

    testImplementation("org.junit.jupiter:junit-jupiter:6.1.3")
    testImplementation("org.assertj:assertj-core:3.27.6")
    testImplementation("org.purpurmc.purpur:purpur-api:26.3.build.2662-stable")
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
    test {
        useJUnitPlatform()
    }
}
