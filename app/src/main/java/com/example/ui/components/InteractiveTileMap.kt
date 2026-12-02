package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.model.Hospital
import com.example.data.network.OpenStreetMapApiService
import com.example.ui.CameraTargetEvent
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sinh
import kotlin.math.tan

private object MapTileCache {
    private const val TILE_SIZE = 256
    private val cache = object : LruCache<String, ImageBitmap>(120) {}
    private val inFlight = mutableSetOf<String>()

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    fun get(key: String): ImageBitmap? = cache.get(key)

    suspend fun loadTile(z: Int, x: Int, y: Int): ImageBitmap? {
        val key = "$z/$x/$y"
        cache.get(key)?.let { return it }
        synchronized(inFlight) {
            if (!inFlight.add(key)) return null
        }
        return try {
            withContext(Dispatchers.IO) {
                val subdomain = listOf("a", "b", "c")[(x + y).mod(3)]
                val urls = listOf(
                    "https://$subdomain.basemaps.cartocdn.com/rastertiles/voyager/$z/$x/$y.png",
                    "https://tile.openstreetmap.org/$z/$x/$y.png"
                )
                for (url in urls) {
                    try {
                        val request = Request.Builder()
                            .url(url)
                            .header("User-Agent", OpenStreetMapApiService.USER_AGENT)
                            .build()
                        client.newCall(request).execute().use { resp ->
                            if (resp.isSuccessful) {
                                val bytes = resp.body?.bytes()
                                if (bytes != null && bytes.isNotEmpty()) {
                                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                    if (bmp != null) {
                                        val img = bmp.asImageBitmap()
                                        cache.put(key, img)
                                        return@withContext img
                                    }
                                }
                            }
                        }
                    } catch (_: Exception) {
                        // Try fallback tile server
                    }
                }
                null
            }
        } finally {
            synchronized(inFlight) { inFlight.remove(key) }
        }
    }

    fun latLonToWorldPx(lat: Double, lon: Double, zoom: Float): Pair<Double, Double> {
        val clampedLat = lat.coerceIn(-85.0511, 85.0511)
        val scale = TILE_SIZE * 2.0.pow(zoom.toDouble())
        val x = (lon + 180.0) / 360.0 * scale
        val latRad = Math.toRadians(clampedLat)
        val y = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * scale
        return x to y
    }

    fun worldPxToLatLon(worldX: Double, worldY: Double, zoom: Float): LatLng {
        val scale = TILE_SIZE * 2.0.pow(zoom.toDouble())
        val lon = worldX / scale * 360.0 - 180.0
        val n = PI - 2.0 * PI * worldY / scale
        val lat = Math.toDegrees(atan(sinh(n)))
        return LatLng(lat.coerceIn(-85.0, 85.0), lon.coerceIn(-180.0, 180.0))
    }
}

@Composable
fun InteractiveTileMap(
    initialCenter: LatLng,
    cameraEvent: CameraTargetEvent?,
    hospitals: List<Hospital>,
    highlightedHospitalId: String?,
    userGpsLocation: LatLng?,
    onCameraIdle: (LatLng) -> Unit,
    onMarkerClick: (Hospital) -> Unit,
    modifier: Modifier = Modifier
) {
    var centerLatLng by remember { mutableStateOf(initialCenter) }
    var zoom by remember { mutableFloatStateOf(13.2f) }
    var tileRenderVersion by remember { mutableIntStateOf(0) }
    var interactionCounter by remember { mutableIntStateOf(0) }

    LaunchedEffect(cameraEvent?.id) {
        val event = cameraEvent ?: return@LaunchedEffect
        centerLatLng = event.target
        zoom = event.zoom.coerceIn(5.5f, 17.5f)
    }

    LaunchedEffect(interactionCounter) {
        if (interactionCounter > 0) {
            delay(450)
            onCameraIdle(centerLatLng)
        }
    }

    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFEAF0EE))
            .testTag("interactive_tile_map")
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        val intZoom = zoom.roundToInt().coerceIn(5, 18)
        val tileScaleFactor = 2.0.pow((zoom - intZoom).toDouble())
        val renderedTilePx = (256.0 * tileScaleFactor).toFloat()

        val (centerWorldX, centerWorldY) = MapTileCache.latLonToWorldPx(
            centerLatLng.latitude,
            centerLatLng.longitude,
            zoom
        )

        val tileZoomWorldX = centerWorldX / tileScaleFactor
        val tileZoomWorldY = centerWorldY / tileScaleFactor

        val halfWInTileZoom = (widthPx / 2.0) / tileScaleFactor
        val halfHInTileZoom = (heightPx / 2.0) / tileScaleFactor

        val minTileX = floor((tileZoomWorldX - halfWInTileZoom) / 256.0).toInt() - 1
        val maxTileX = ceil((tileZoomWorldX + halfWInTileZoom) / 256.0).toInt() + 1
        val minTileY = floor((tileZoomWorldY - halfHInTileZoom) / 256.0).toInt() - 1
        val maxTileY = ceil((tileZoomWorldY + halfHInTileZoom) / 256.0).toInt() + 1
        val maxIndex = (1 shl intZoom)

        // Prefetch visible tiles asynchronously
        LaunchedEffect(intZoom, minTileX, maxTileX, minTileY, maxTileY) {
            for (tx in minTileX..maxTileX) {
                for (ty in minTileY..maxTileY) {
                    if (ty in 0 until maxIndex) {
                        val wrappedX = ((tx % maxIndex) + maxIndex) % maxIndex
                        if (MapTileCache.get("$intZoom/$wrappedX/$ty") == null) {
                            launch {
                                val loaded = MapTileCache.loadTile(intZoom, wrappedX, ty)
                                if (loaded != null) {
                                    tileRenderVersion++
                                }
                            }
                        }
                    }
                }
            }
        }

        // Tile canvas with pan + pinch-to-zoom gestures
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        val nextZoom = (zoom + ln(gestureZoom.coerceIn(0.5f, 2f).toDouble()).toFloat() / ln(2.0).toFloat())
                            .coerceIn(5.0f, 17.8f)
                        val (wx, wy) = MapTileCache.latLonToWorldPx(
                            centerLatLng.latitude,
                            centerLatLng.longitude,
                            nextZoom
                        )
                        val nextLatLng = MapTileCache.worldPxToLatLon(
                            wx - pan.x.toDouble(),
                            wy - pan.y.toDouble(),
                            nextZoom
                        )
                        zoom = nextZoom
                        centerLatLng = nextLatLng
                        interactionCounter++
                    }
                }
        ) {
            // Read render version so Compose invalidates draw when new tiles arrive
            val versionTick = tileRenderVersion
            if (versionTick >= 0) {
                for (tx in minTileX..maxTileX) {
                    for (ty in minTileY..maxTileY) {
                        if (ty !in 0 until maxIndex) continue
                        val wrappedX = ((tx % maxIndex) + maxIndex) % maxIndex
                        val tile = MapTileCache.get("$intZoom/$wrappedX/$ty")

                        val screenX = ((tx * 256.0 - tileZoomWorldX) * tileScaleFactor + widthPx / 2.0).roundToInt()
                        val screenY = ((ty * 256.0 - tileZoomWorldY) * tileScaleFactor + heightPx / 2.0).roundToInt()
                        val tileSizeInt = ceil(renderedTilePx).toInt() + 1

                        if (tile != null) {
                            drawImage(
                                image = tile,
                                dstOffset = IntOffset(screenX, screenY),
                                dstSize = IntSize(tileSizeInt, tileSizeInt)
                            )
                        } else {
                            drawRect(
                                color = Color(0xFFE4ECEB),
                                topLeft = Offset(screenX.toFloat(), screenY.toFloat()),
                                size = androidx.compose.ui.geometry.Size(tileSizeInt.toFloat(), tileSizeInt.toFloat())
                            )
                        }
                    }
                }
            }

            // Draw live GPS pulsing dot if available
            userGpsLocation?.let { gps ->
                val (gx, gy) = MapTileCache.latLonToWorldPx(gps.latitude, gps.longitude, zoom)
                val sx = (gx - centerWorldX + widthPx / 2.0).toFloat()
                val sy = (gy - centerWorldY + heightPx / 2.0).toFloat()
                if (sx in -40f..(widthPx + 40f) && sy in -40f..(heightPx + 40f)) {
                    drawCircle(
                        color = Color(0x331A73E8),
                        radius = 34f,
                        center = Offset(sx, sy)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 15f,
                        center = Offset(sx, sy)
                    )
                    drawCircle(
                        color = Color(0xFF1A73E8),
                        radius = 10f,
                        center = Offset(sx, sy)
                    )
                }
            }
        }

        // Overlay interactive hospital markers
        val sortedHospitals = remember(hospitals, highlightedHospitalId) {
            hospitals.sortedBy { it.id == highlightedHospitalId }
        }
        sortedHospitals.forEach { hospital ->
            val (hx, hy) = MapTileCache.latLonToWorldPx(hospital.latitude, hospital.longitude, zoom)
            val screenX = (hx - centerWorldX + widthPx / 2.0).roundToInt()
            val screenY = (hy - centerWorldY + heightPx / 2.0).roundToInt()

            if (screenX in -100..(widthPx.toInt() + 100) && screenY in -100..(heightPx.toInt() + 100)) {
                val isSelected = hospital.id == highlightedHospitalId
                val pinSizePx = with(density) { (if (isSelected) 44.dp else 34.dp).roundToPx() }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = screenX - (pinSizePx / 2),
                                y = screenY - pinSizePx
                            )
                        }
                        .clickable { onMarkerClick(hospital) }
                        .testTag("map_pin_${hospital.id}")
                ) {
                    if (isSelected) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shadowElevation = 4.dp,
                            modifier = Modifier.padding(bottom = 2.dp)
                        ) {
                            Text(
                                text = hospital.name,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(if (isSelected) 44.dp else 34.dp)
                            .shadow(if (isSelected) 8.dp else 4.dp, CircleShape)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    hospital.isOpen24Hours -> MaterialTheme.colorScheme.tertiary
                                    else -> MaterialTheme.colorScheme.secondary
                                }
                            )
                            .border(2.5.dp, Color.White, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocalHospital,
                            contentDescription = hospital.name,
                            tint = Color.White,
                            modifier = Modifier.size(if (isSelected) 22.dp else 18.dp)
                        )
                    }
                }
            }
        }

        // Floating Zoom Controls (Right Center)
        Surface(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 16.dp),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.95f),
            shadowElevation = 4.dp
        ) {
            Column(verticalArrangement = Arrangement.Center) {
                IconButton(
                    onClick = { zoom = (zoom + 1f).coerceAtMost(17.5f) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("map_zoom_in_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Zoom in",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = { zoom = (zoom - 1f).coerceAtLeast(5.5f) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("map_zoom_out_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Remove,
                        contentDescription = "Zoom out",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // OpenStreetMap attribution pill
        Surface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = 4.dp),
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.8f)
        ) {
            Text(
                text = "© OpenStreetMap • CARTO",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}
