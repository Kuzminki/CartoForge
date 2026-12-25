package fr.cartoforge.map

import org.mapsforge.map.awt.graphics.AwtGraphicFactory
import org.mapsforge.map.awt.view.MapView
import org.mapsforge.map.layer.cache.InMemoryTileCache
import org.mapsforge.map.layer.renderer.TileRendererLayer
import org.mapsforge.map.reader.MapFile
import org.mapsforge.map.rendertheme.ExternalRenderTheme
import org.mapsforge.map.rendertheme.InternalRenderTheme
import java.awt.BorderLayout
import java.awt.Dimension
import java.nio.file.Path
import javax.swing.JPanel

/** Swing host for the Mapsforge AWT renderer; Compose embeds it with SwingPanel. */
class MapsforgeMapPanel : JPanel(BorderLayout()), AutoCloseable {
    private val mapView = MapView()
    private var mapFile: MapFile? = null
    private var activeLayer: TileRendererLayer? = null

    init {
        preferredSize = Dimension(900, 700)
        add(mapView, BorderLayout.CENTER)
    }

    fun openMap(path: Path, themePath: Path?, resetViewport: Boolean = true) {
        val nextMap = MapFile(path.toFile())
        try {
            val cache = InMemoryTileCache(256)
            val nextLayer = TileRendererLayer(
                cache,
                nextMap,
                mapView.model.mapViewPosition,
                AwtGraphicFactory.INSTANCE,
            )
            if (themePath == null) {
                nextLayer.setXmlRenderTheme(InternalRenderTheme.DEFAULT)
            } else {
                nextLayer.setXmlRenderTheme(ExternalRenderTheme(themePath.toFile()))
            }

            mapView.layerManager.layers.clear()
            mapView.layerManager.layers.add(nextLayer)
            mapFile?.close()
            mapFile = nextMap
            activeLayer = nextLayer

            if (resetViewport) {
                mapView.model.mapViewPosition.setCenter(nextMap.boundingBox().centerPoint)
                mapView.model.mapViewPosition.setZoomLevel(8.toByte())
            }
        } catch (failure: Throwable) {
            nextMap.close()
            throw failure
        }
    }

    override fun close() {
        mapView.layerManager.layers.clear()
        activeLayer = null
        mapFile?.close()
        mapFile = null
    }
}
