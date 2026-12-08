pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "ControlCenter"
include(":app")

// Security floor for libraries that arrive transitively: the Android Gradle plugin and lint bring
// Bouncy Castle, Guava, jose4j, JDOM, Commons Lang and HttpClient, and androidx.car.app:app brings
// Guava into the APK. Any older request is raised to the patched version; newer ones are kept.
// Remove an entry once the libraries that bring it already resolve to this version or newer.
val securityFloor = mapOf(
    "com.google.guava:guava" to "33.8.0", // flavor (-jre/-android) kept from the request
    "org.bouncycastle:bcprov-jdk18on" to "1.87",
    "org.bouncycastle:bcpkix-jdk18on" to "1.87",
    "org.bouncycastle:bcutil-jdk18on" to "1.87",
    "org.bitbucket.b_c:jose4j" to "0.9.7",
    "org.jdom:jdom2" to "2.0.6.1",
    "org.apache.commons:commons-lang3" to "3.22.0",
    "org.apache.httpcomponents:httpclient" to "4.5.14",
)

fun isOlder(version: String, floor: String): Boolean {
    val a = version.split('.', '-').map { it.toIntOrNull() ?: 0 }
    val b = floor.split('.', '-').map { it.toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(a.size, b.size)) {
        val d = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
        if (d != 0) return d < 0
    }
    return false
}

fun ResolutionStrategy.raiseToSecurityFloor() = eachDependency {
    val floor = securityFloor["${requested.group}:${requested.name}"] ?: return@eachDependency
    val version = requested.version ?: return@eachDependency
    // Ranges and dynamic versions (latest.release, 33.+, [1.80,)) may resolve above the floor: leave them.
    if (version.isEmpty() || version.any { it in "[](),+" } || version.startsWith("latest.")) return@eachDependency
    if (!isOlder(version, floor)) return@eachDependency
    val patched = if (requested.name == "guava") {
        floor + if (version.endsWith("-android")) "-android" else "-jre"
    } else {
        floor
    }
    useVersion(patched)
    because("security floor in settings.gradle.kts")
}

gradle.allprojects {
    buildscript.configurations.configureEach { resolutionStrategy.raiseToSecurityFloor() }
    configurations.configureEach { resolutionStrategy.raiseToSecurityFloor() }
}
