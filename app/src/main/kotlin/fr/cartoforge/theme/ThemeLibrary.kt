package fr.cartoforge.theme

import java.nio.file.Files
import java.nio.file.Path

data class ThemeFile(val path: Path) {
    val name: String get() = path.fileName.toString().removeSuffix(".xml")
}

object ThemeLibrary {
    fun defaultThemes(): List<ThemeFile> {
        val configured = System.getProperty("cartoforge.styles.dir")?.let { Path.of(it) }
        val workingDirectory = Path.of(System.getProperty("user.dir")).toAbsolutePath()
        val candidates = listOfNotNull(
            configured,
            workingDirectory.resolve("styles"),
            workingDirectory.resolve("../styles").normalize(),
            workingDirectory.resolve("../../styles").normalize(),
        ).distinct()

        val root = candidates.firstOrNull { Files.isDirectory(it) } ?: installBundledStyles() ?: return emptyList()
        return Files.walk(root).use { paths ->
            paths.filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".xml", ignoreCase = true) }
                .map { ThemeFile(it.toAbsolutePath().normalize()) }
                .sorted(compareBy { it.name.lowercase() })
                .toList()
        }
    }

    private fun installBundledStyles(): Path? {
        val catalog = ThemeLibrary::class.java.getResourceAsStream("/styles/catalog.txt") ?: return null
        val root = Path.of(
            System.getProperty("user.home"),
            "Library", "Application Support", "CartoForge", "styles",
        )
        val entries = catalog.bufferedReader().use { it.readLines() }.filter(String::isNotBlank)
        entries.forEach { relative ->
            val destination = root.resolve(relative)
            if (Files.exists(destination)) return@forEach
            val resource = ThemeLibrary::class.java.getResourceAsStream("/styles/$relative") ?: return@forEach
            destination.parent?.let { Files.createDirectories(it) }
            resource.use { Files.copy(it, destination) }
        }
        return root.takeIf { Files.isDirectory(it) }
    }
}
