package fr.cartoforge.theme

import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.nio.file.Files
import java.nio.file.Path
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.OutputKeys
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult

data class ThemeMenuEntry(
    val id: String,
    val name: String,
    val isProfile: Boolean,
    val enabled: Boolean? = null,
)

data class ThemeStyleItem(
    val index: Int,
    val elementName: String,
    val selector: String,
)

data class ThemeProperty(
    val key: String,
    val label: String,
    val value: String,
)

/** Editable, namespace-aware view of a Mapsforge render-theme XML document. */
class ThemeDocument private constructor(
    val source: Path,
    private val document: Document,
) : AutoCloseable {
    private var previewPath: Path? = null

    fun menuEntries(): List<ThemeMenuEntry> {
        val menu = document.getElementsByTagNameNS(MAPSFORGE_NS, "stylemenu").item(0) as? Element
            ?: return emptyList()
        return menu.childElements()
            .filter { it.localName == "layer" && it.hasAttribute("id") }
            .map { layer ->
                val names = layer.childElements().filter { it.localName == "name" }
                val name = names.firstOrNull { it.getAttribute("lang") == "fr" }
                    ?: names.firstOrNull { it.getAttribute("lang") == "en" }
                    ?: names.firstOrNull()
                val isProfile = !layer.hasAttribute("enabled")
                ThemeMenuEntry(
                    id = layer.getAttribute("id"),
                    name = name?.getAttribute("value")?.takeIf(String::isNotBlank)
                        ?: layer.getAttribute("id"),
                    isProfile = isProfile,
                    enabled = if (isProfile) null else layer.getAttribute("enabled").toBoolean(),
                )
            }
    }

    fun selectedProfileId(): String? = styleMenu()?.getAttribute("defaultvalue")?.takeIf(String::isNotBlank)

    fun selectProfile(id: String) {
        val profile = menuEntries().firstOrNull { it.id == id && it.isProfile }
            ?: error("Profil Mapsforge introuvable : $id")
        styleMenu()?.setAttribute("defaultvalue", profile.id)
    }

    fun setLayerEnabled(id: String, enabled: Boolean) {
        val layer = menuEntries().firstOrNull { it.id == id && !it.isProfile }
            ?: error("Couche Mapsforge introuvable : $id")
        val element = styleMenu()!!.childElements().first { it.localName == "layer" && it.getAttribute("id") == layer.id }
        element.setAttribute("enabled", enabled.toString())
    }

    fun styleItems(): List<ThemeStyleItem> = styleElements().mapIndexed { index, element ->
        ThemeStyleItem(index, element.localName, describeSelector(element))
    }

    fun properties(index: Int): List<ThemeProperty> {
        val element = styleElements().getOrNull(index) ?: return emptyList()
        val keys = EDITABLE_ATTRIBUTES[element.localName].orEmpty()
        val result = keys.mapNotNull { key ->
            if (!element.hasAttribute(key)) return@mapNotNull null
            ThemeProperty(key, key, element.getAttribute(key))
        }.toMutableList()

        val rule = nearestRule(element)
        listOf("zoom-min", "zoom-max").forEach { key ->
            if (rule?.hasAttribute(key) == true) {
                result += ThemeProperty("rule:$key", key, rule.getAttribute(key))
            }
        }
        return result
    }

    fun setProperty(index: Int, key: String, value: String) {
        val element = styleElements().getOrNull(index) ?: error("Élément de style introuvable")
        val target = (if (key.startsWith("rule:")) nearestRule(element) else element)
            ?: error("Règle Mapsforge introuvable")
        val attribute = key.removePrefix("rule:")
        val allowed = if (key.startsWith("rule:")) {
            attribute in setOf("zoom-min", "zoom-max")
        } else {
            attribute in EDITABLE_ATTRIBUTES[element.localName].orEmpty()
        }
        require(allowed) {
            "Propriété non modifiable : $key"
        }
        if (value.isBlank()) target.removeAttribute(attribute) else target.setAttribute(attribute, value)
    }

    /** Writes an isolated theme copy beside the source so relative icon paths still resolve. */
    fun previewFile(): Path {
        val path = previewPath ?: run {
            val parent = source.toAbsolutePath().parent
                ?: error("Le thème doit se trouver dans un répertoire local")
            Files.createTempFile(parent, ".cartoforge-preview-", ".xml").also { previewPath = it }
        }
        write(path)
        return path
    }

    fun saveAs(destination: Path) {
        write(destination)
    }

    private fun write(destination: Path) {
        destination.toAbsolutePath().parent?.let { Files.createDirectories(it) }
        val transformerFactory = TransformerFactory.newInstance()
        runCatching { transformerFactory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "") }
        runCatching { transformerFactory.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "") }
        val transformer = transformerFactory.newTransformer().apply {
            setOutputProperty(OutputKeys.ENCODING, "UTF-8")
            setOutputProperty(OutputKeys.INDENT, "no")
        }
        Files.newOutputStream(destination).use { output ->
            transformer.transform(DOMSource(document), StreamResult(output))
        }
    }

    private fun styleMenu(): Element? =
        document.getElementsByTagNameNS(MAPSFORGE_NS, "stylemenu").item(0) as? Element

    private fun styleElements(): List<Element> {
        val result = mutableListOf<Element>()
        fun visit(element: Element) {
            if (element.localName == "stylemenu") return
            if (element.localName in EDITABLE_ATTRIBUTES) result += element
            element.childElements().forEach(::visit)
        }
        visit(document.documentElement)
        return result
    }

    private fun describeSelector(element: Element): String {
        val rule = nearestRule(element) ?: return ""
        val parts = listOf("e", "k", "v", "zoom-min", "zoom-max")
            .mapNotNull { key -> rule.getAttribute(key).takeIf(String::isNotBlank)?.let { "$key=$it" } }
        return parts.joinToString(" · ")
    }

    private fun nearestRule(element: Element): Element? {
        var current: Node? = element.parentNode
        while (current is Element) {
            if (current.localName == "rule") return current
            current = current.parentNode
        }
        return null
    }

    override fun close() {
        previewPath?.let { runCatching { Files.deleteIfExists(it) } }
        previewPath = null
    }

    companion object {
        const val MAPSFORGE_NS = "http://mapsforge.org/renderTheme"

        private val EDITABLE_ATTRIBUTES = mapOf(
            "line" to listOf("stroke", "stroke-width", "stroke-dasharray", "stroke-linecap", "stroke-linejoin"),
            "area" to listOf("fill", "stroke", "stroke-width"),
            "symbol" to listOf("src", "symbol-width", "symbol-height"),
            "caption" to listOf("fill", "stroke", "stroke-width", "font-size", "font-style", "font-family", "priority"),
            "pathText" to listOf("fill", "stroke", "stroke-width", "font-size", "font-style", "font-family", "repeat-gap"),
            "circle" to listOf("fill", "stroke", "stroke-width", "radius", "scale-radius"),
            "lineSymbol" to listOf("src", "symbol-id", "symbol-width", "symbol-height", "repeat", "repeat-gap"),
        )

        fun load(path: Path): ThemeDocument {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                isXIncludeAware = false
                setExpandEntityReferences(false)
                setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                setFeature("http://xml.org/sax/features/external-general-entities", false)
                setFeature("http://xml.org/sax/features/external-parameter-entities", false)
                setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "")
                setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "")
            }
            val parsed = Files.newInputStream(path).use { factory.newDocumentBuilder().parse(it) }
            require(parsed.documentElement.localName == "rendertheme") {
                "Ce fichier ne semble pas être un thème Mapsforge."
            }
            return ThemeDocument(path.toAbsolutePath().normalize(), parsed)
        }
    }
}

private fun Element.childElements(): List<Element> = buildList {
    for (index in 0 until childNodes.length) {
        (childNodes.item(index) as? Element)?.let(::add)
    }
}
