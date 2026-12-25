plugins {
    kotlin("jvm")
    kotlin("plugin.compose")
    id("org.jetbrains.compose")
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation("org.mapsforge:mapsforge-map-awt:0.21.0")
    implementation("org.mapsforge:mapsforge-map-reader:0.21.0")
}

tasks.processResources {
    val styleRoot = rootProject.file("styles")
    from(styleRoot) { into("styles") }
    doLast {
        val entries = styleRoot.walkTopDown()
            .filter { it.isFile }
            .map { it.relativeTo(styleRoot).invariantSeparatorsPath }
            .sorted()
            .toList()
        val catalog = destinationDirectory.get().asFile.resolve("styles/catalog.txt")
        catalog.parentFile.mkdirs()
        catalog.writeText(entries.joinToString("\n"))
    }
}

compose.desktop {
    application {
        mainClass = "fr.cartoforge.MainKt"

        nativeDistributions {
            targetFormats(org.jetbrains.compose.desktop.application.dsl.TargetFormat.Dmg)
            packageName = "CartoForge"
            packageVersion = "0.1.0"

            macOS {
                bundleID = "fr.cartoforge.app"
            }
        }
    }
}

tasks.register<Copy>("stageMacDmg") {
    dependsOn("packageDmg")
    from(layout.buildDirectory.dir("compose/binaries/main/dmg")) {
        include("*.dmg")
    }
    into(rootProject.layout.projectDirectory.dir("dist/macos"))
}
