package io.demonad.monolith.weather

import com.noop.ui.LOCATION_REQUEST
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Android 12+ ignores a FINE-only location request on some releases and logs "ACCESS_FINE_LOCATION must be
 * requested with ACCESS_COARSE_LOCATION". Pins the fix: COARSE is declared, and the GPS request asks for both.
 */
class LocationPermissionGuardTest {
    private val fine = "android.permission.ACCESS_FINE_LOCATION"
    private val coarse = "android.permission.ACCESS_COARSE_LOCATION"

    @Test fun gpsRequestAsksForFineWithCoarse() {
        assertTrue(LOCATION_REQUEST.contentToString(), LOCATION_REQUEST.toSet() == setOf(fine, coarse))
    }

    @Test fun manifestDeclaresCoarse() {
        val root = listOf(File("src"), File("app/src"), File("android/app/src")).first { it.isDirectory }
        val manifest = File(root, "main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("\"$coarse\""))
        assertTrue(manifest.contains("\"$fine\""))
    }

    @Test fun weatherAsksForCoarseOnly() {
        val root = listOf(File("src"), File("app/src"), File("android/app/src")).first { it.isDirectory }
        val src = File(root, "main/java/io/demonad/monolith/weather/WeatherSource.kt").readText()
        assertTrue(src.contains("launcher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)"))
        assertTrue(!src.contains("launch(Manifest.permission.ACCESS_FINE_LOCATION)"))
    }
}
