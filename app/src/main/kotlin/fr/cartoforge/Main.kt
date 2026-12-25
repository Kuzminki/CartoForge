package fr.cartoforge

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import fr.cartoforge.map.MapsforgeMapPanel
import fr.cartoforge.theme.ThemeDocument
import fr.cartoforge.theme.ThemeFile
import fr.cartoforge.theme.ThemeLibrary
import fr.cartoforge.theme.ThemeMenuEntry
import fr.cartoforge.theme.ThemeProperty
import fr.cartoforge.theme.ThemeStyleItem
import java.awt.FileDialog
import java.awt.Frame
import java.io.FilenameFilter
import java.nio.file.Path
import javax.swing.SwingUtilities

fun main() = application {
    val mapPanel = remember { MapsforgeMapPanel() }
    Window(
        onCloseRequest = { exitApplication() },
        title = "CartoForge",
        state = rememberWindowState(width = 1480.dp, height = 920.dp),
    ) {
        AppContent(mapPanel)
    }
}

@Composable
private fun AppContent(mapPanel: MapsforgeMapPanel) {
    var mapPath by remember { mutableStateOf<Path?>(null) }
    val initialThemes = remember { ThemeLibrary.defaultThemes() }
    var themes by remember { mutableStateOf(initialThemes) }
    var themeDocument by remember(initialThemes) {
        mutableStateOf(initialThemes.firstOrNull()?.path?.let { path -> runCatching { ThemeDocument.load(path) }.getOrNull() })
    }
    var selectedStyleIndex by remember { mutableStateOf<Int?>(null) }
    var styleSearch by remember { mutableStateOf("") }
    var editorRevision by remember { mutableStateOf(0) }
    var status by remember { mutableStateOf("Choisis une carte Mapsforge pour commencer.") }

    DisposableEffect(mapPanel) { onDispose { mapPanel.close() } }
    DisposableEffect(themeDocument) {
        val openedDocument = themeDocument
        onDispose { openedDocument?.close() }
    }

    fun refreshMap(resetViewport: Boolean = false) {
        val currentMap = mapPath ?: return
        val previewTheme = runCatching { themeDocument?.previewFile() }.getOrElse {
            status = "Erreur dans le thème : ${it.message ?: "fichier invalide"}"
            return
        }
        runOnSwingThread {
            runCatching { mapPanel.openMap(currentMap, previewTheme, resetViewport) }
                .onSuccess { status = "Aperçu actualisé · ${currentMap.fileName}" }
                .onFailure { status = "Impossible de rendre la carte : ${it.message ?: it.javaClass.simpleName}" }
        }
    }

    fun loadTheme(path: Path) {
        val loaded = runCatching { ThemeDocument.load(path) }.getOrElse {
            status = "Impossible d’ouvrir le thème : ${it.message ?: "XML invalide"}"
            return
        }
        themeDocument?.close()
        themeDocument = loaded
        selectedStyleIndex = null
        editorRevision++
        status = "Thème chargé · ${path.fileName}"
        refreshMap()
    }

    fun openMap(path: Path) {
        mapPath = path
        status = "Ouverture de ${path.fileName}…"
        refreshMap(resetViewport = true)
    }

    MaterialTheme(colorScheme = lightColorScheme()) {
        Column(Modifier.fillMaxSize().background(Color(0xFFF4F5F7))) {
            TopBar(
                onOpenMap = {
                    chooseOpenFile("Ouvrir une carte Mapsforge", ".map")?.let(::openMap)
                },
                onAddTheme = {
                    chooseOpenFile("Ouvrir un thème Mapsforge", ".xml")?.let { path ->
                        themes = (themes + ThemeFile(path)).distinctBy { it.path }
                        loadTheme(path)
                    }
                },
                onSaveTheme = {
                    val document = themeDocument
                    if (document == null) {
                        status = "Ouvre un thème avant de l’enregistrer."
                    } else {
                        chooseSaveFile(document.source.fileName.toString())?.let { destination ->
                            runCatching { document.saveAs(destination) }
                                .onSuccess { status = "Copie enregistrée · ${destination.fileName}" }
                                .onFailure { status = "Échec de l’enregistrement : ${it.message}" }
                        }
                    }
                },
                onRefresh = { refreshMap() },
            )

            Row(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                LeftPanel(
                    mapPath = mapPath,
                    themes = themes,
                    selectedTheme = themeDocument?.source,
                    entries = remember(themeDocument, editorRevision) { themeDocument?.menuEntries().orEmpty() },
                    selectedProfile = remember(themeDocument, editorRevision) { themeDocument?.selectedProfileId() },
                    onOpenMap = { chooseOpenFile("Ouvrir une carte Mapsforge", ".map")?.let(::openMap) },
                    onLoadTheme = ::loadTheme,
                    onSelectProfile = { id ->
                        runCatching { themeDocument?.selectProfile(id) }
                            .onSuccess { editorRevision++; refreshMap() }
                            .onFailure { status = it.message ?: "Impossible de sélectionner ce profil." }
                    },
                    onSetLayerEnabled = { id, enabled ->
                        runCatching { themeDocument?.setLayerEnabled(id, enabled) }
                            .onSuccess { editorRevision++; refreshMap() }
                            .onFailure { status = it.message ?: "Impossible de modifier cette couche." }
                    },
                )

                Spacer(Modifier.width(8.dp))
                Card(Modifier.weight(1f).fillMaxHeight()) {
                    Box(Modifier.fillMaxSize().padding(1.dp)) {
                        SwingPanel(
                            factory = { mapPanel },
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (mapPath == null) {
                            Surface(
                                modifier = Modifier.align(Alignment.Center),
                                shape = RoundedCornerShape(12.dp),
                                tonalElevation = 5.dp,
                            ) {
                                Text(
                                    "Ouvre un fichier .map pour afficher la carte",
                                    Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                                    color = Color(0xFF4B5563),
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.width(8.dp))
                StylePanel(
                    document = themeDocument,
                    selectedIndex = selectedStyleIndex,
                    search = styleSearch,
                    revision = editorRevision,
                    onSearchChange = { styleSearch = it },
                    onSelectStyle = { selectedStyleIndex = it },
                    onApply = { values ->
                        val index = selectedStyleIndex
                        val document = themeDocument
                        if (index != null && document != null) {
                            runCatching { values.forEach { (key, value) -> document.setProperty(index, key, value) } }
                                .onSuccess { editorRevision++; refreshMap() }
                                .onFailure { status = "Propriété invalide : ${it.message}" }
                        }
                    },
                )
            }

            Surface(color = Color(0xFFE8EBEF)) {
                Text(status, Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), color = Color(0xFF4B5563))
            }
        }
    }
}

@Composable
private fun TopBar(
    onOpenMap: () -> Unit,
    onAddTheme: () -> Unit,
    onSaveTheme: () -> Unit,
    onRefresh: () -> Unit,
) {
    Surface(color = Color.White, shadowElevation = 2.dp) {
        Row(
            Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("CartoForge", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onOpenMap) { Text("Ouvrir une carte") }
            TextButton(onClick = onAddTheme) { Text("Ajouter un thème") }
            TextButton(onClick = onRefresh) { Text("Actualiser l’aperçu") }
            Button(onClick = onSaveTheme) { Text("Enregistrer une copie") }
        }
    }
}

@Composable
private fun LeftPanel(
    mapPath: Path?,
    themes: List<ThemeFile>,
    selectedTheme: Path?,
    entries: List<ThemeMenuEntry>,
    selectedProfile: String?,
    onOpenMap: () -> Unit,
    onLoadTheme: (Path) -> Unit,
    onSelectProfile: (String) -> Unit,
    onSetLayerEnabled: (String, Boolean) -> Unit,
) {
    Surface(Modifier.width(280.dp).fillMaxHeight(), color = Color.White, shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.fillMaxSize().padding(14.dp)) {
            Text("Carte", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onOpenMap) { Text(if (mapPath == null) "Choisir un fichier .map" else "Changer de carte") }
            Text(mapPath?.fileName?.toString() ?: "Aucune carte ouverte", color = Color(0xFF667085), style = MaterialTheme.typography.bodySmall)

            PanelDivider()
            Text("Thèmes", fontWeight = FontWeight.SemiBold)
            if (themes.isEmpty()) {
                Text("Aucun thème trouvé. Ajoute un fichier XML avec le bouton ci-dessus.", Modifier.padding(vertical = 8.dp), color = Color(0xFF667085), style = MaterialTheme.typography.bodySmall)
            } else {
                LazyColumn(Modifier.height(155.dp).fillMaxWidth()) {
                    items(themes, key = { it.path.toString() }) { theme ->
                        val selected = theme.path == selectedTheme
                        Text(
                            theme.name,
                            Modifier.fillMaxWidth()
                                .background(if (selected) Color(0xFFE9F1FF) else Color.Transparent, RoundedCornerShape(6.dp))
                                .clickable { onLoadTheme(theme.path) }
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            color = if (selected) Color(0xFF1D4ED8) else Color(0xFF344054),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            PanelDivider()
            Text("Profils", fontWeight = FontWeight.SemiBold)
            val profiles = entries.filter(ThemeMenuEntry::isProfile)
            if (profiles.isEmpty()) {
                Text("Ce thème ne déclare pas de profils.", Modifier.padding(vertical = 6.dp), color = Color(0xFF667085), style = MaterialTheme.typography.bodySmall)
            } else {
                profiles.forEach { profile ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = profile.id == selectedProfile,
                            onClick = { onSelectProfile(profile.id) },
                        )
                        Text(profile.name, Modifier.clickable { onSelectProfile(profile.id) }, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            PanelDivider()
            Text("Couches", fontWeight = FontWeight.SemiBold)
            val layers = entries.filterNot(ThemeMenuEntry::isProfile)
            if (layers.isEmpty()) {
                Text("Aucune couche optionnelle.", Modifier.padding(vertical = 6.dp), color = Color(0xFF667085), style = MaterialTheme.typography.bodySmall)
            } else {
                LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                    items(layers, key = ThemeMenuEntry::id) { layer ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(layer.name, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            Switch(
                                checked = layer.enabled == true,
                                onCheckedChange = { onSetLayerEnabled(layer.id, it) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StylePanel(
    document: ThemeDocument?,
    selectedIndex: Int?,
    search: String,
    revision: Int,
    onSearchChange: (String) -> Unit,
    onSelectStyle: (Int) -> Unit,
    onApply: (Map<String, String>) -> Unit,
) {
    val allItems = remember(document, revision) { document?.styleItems().orEmpty() }
    val filteredItems = remember(allItems, search) {
        if (search.isBlank()) allItems else allItems.filter {
            it.elementName.contains(search, ignoreCase = true) || it.selector.contains(search, ignoreCase = true)
        }
    }
    val properties = remember(document, selectedIndex, revision) {
        if (document == null || selectedIndex == null) emptyList() else document.properties(selectedIndex)
    }
    val values = remember(document, selectedIndex, revision) {
        mutableStateMapOf<String, String>().apply { properties.forEach { put(it.key, it.value) } }
    }
    val selectedItem = selectedIndex?.let { allItems.getOrNull(it) }

    Surface(Modifier.width(360.dp).fillMaxHeight(), color = Color.White, shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.fillMaxSize().padding(14.dp)) {
            Text("Règles de style", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = search,
                onValueChange = onSearchChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Filtrer les règles") },
            )
            Text("${filteredItems.size} éléments", Modifier.padding(top = 4.dp, bottom = 6.dp), color = Color(0xFF667085), style = MaterialTheme.typography.labelSmall)
            LazyColumn(Modifier.weight(0.58f).fillMaxWidth()) {
                itemsIndexed(filteredItems, key = { _, item -> item.index }) { _, item ->
                    val selected = item.index == selectedIndex
                    Column(
                        Modifier.fillMaxWidth()
                            .background(if (selected) Color(0xFFE9F1FF) else Color.Transparent, RoundedCornerShape(6.dp))
                            .clickable { onSelectStyle(item.index) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        Text("<${item.elementName}>", color = if (selected) Color(0xFF1D4ED8) else Color(0xFF344054), style = MaterialTheme.typography.labelMedium)
                        if (item.selector.isNotBlank()) {
                            Text(item.selector, color = Color(0xFF667085), style = MaterialTheme.typography.labelSmall, maxLines = 2)
                        }
                    }
                }
            }

            PanelDivider()
            Text("Propriétés", fontWeight = FontWeight.SemiBold)
            if (document == null) {
                Text("Choisis un thème XML pour éditer ses styles.", Modifier.padding(vertical = 8.dp), color = Color(0xFF667085), style = MaterialTheme.typography.bodySmall)
            } else if (selectedItem == null || properties.isEmpty()) {
                Text("Sélectionne une ligne ou une surface dans la liste.", Modifier.padding(vertical = 8.dp), color = Color(0xFF667085), style = MaterialTheme.typography.bodySmall)
            } else {
                Text(selectedItem.selector.ifBlank { "<${selectedItem.elementName}>" }, Modifier.padding(top = 5.dp, bottom = 8.dp), color = Color(0xFF667085), style = MaterialTheme.typography.labelSmall, maxLines = 2)
                Column(Modifier.weight(0.42f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    properties.forEach { property ->
                        PropertyField(property, values[property.key] ?: property.value) { values[property.key] = it }
                    }
                    Button(
                        onClick = { onApply(values.toMap()) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Appliquer et actualiser") }
                }
            }
        }
    }
}

@Composable
private fun PropertyField(property: ThemeProperty, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(property.label) },
    )
}

@Composable
private fun PanelDivider() {
    Spacer(Modifier.height(10.dp))
    Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFE6E8EC)))
    Spacer(Modifier.height(10.dp))
}

private fun chooseOpenFile(title: String, extension: String): Path? {
    val dialog = FileDialog(null as Frame?, title, FileDialog.LOAD).apply {
        filenameFilter = FilenameFilter { _, name -> name.endsWith(extension, ignoreCase = true) }
        isVisible = true
    }
    val directory = dialog.directory ?: return null
    val file = dialog.file ?: return null
    return Path.of(directory, file)
}

private fun chooseSaveFile(initialName: String): Path? {
    val dialog = FileDialog(null as Frame?, "Enregistrer le thème sous", FileDialog.SAVE).apply {
        file = if (initialName.endsWith(".xml", ignoreCase = true)) initialName else "$initialName.xml"
        isVisible = true
    }
    val directory = dialog.directory ?: return null
    val file = dialog.file ?: return null
    return Path.of(directory, if (file.endsWith(".xml", ignoreCase = true)) file else "$file.xml")
}

private fun runOnSwingThread(action: () -> Unit) {
    if (SwingUtilities.isEventDispatchThread()) action() else SwingUtilities.invokeLater(action)
}
