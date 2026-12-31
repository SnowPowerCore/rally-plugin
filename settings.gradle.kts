plugins {
    // Auto-provisions the JDK required by the toolchain into GRADLE_USER_HOME
    // (kept inside this workspace by build.cmd) — no system-wide installs.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "rally-plugin"

// Single source of repositories for every project (root included — Spotless
// fetches its formatter tooling through these). FAIL_ON_PROJECT_REPOS keeps
// per-project repositories blocks from reappearing.
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven("https://repo.purpurmc.org/snapshots")
        mavenCentral()
    }
}

include(":core")
include(":infrastructure")
include(":plugin")
