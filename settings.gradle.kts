plugins {
    // Auto-provisions the JDK required by the toolchain into GRADLE_USER_HOME
    // (kept inside this workspace by build.cmd) — no system-wide installs.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "rally-plugin"

include(":core")
include(":infrastructure")
include(":plugin")
