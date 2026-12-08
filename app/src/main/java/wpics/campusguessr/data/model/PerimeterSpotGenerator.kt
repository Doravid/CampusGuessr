// David Peterson + Thanh Ho
package wpics.campusguessr.data.model

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import wpics.campusguessr.BuildConfig
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class PerimeterSpot(
    val id: String,
    val name: String,
    val panoId: String,
    val targetLat: Double,
    val targetLng: Double
)

object PerimeterSpotGenerator {

    private const val TAG = "PerimeterSpot"

    suspend fun generateSpots(
        centerLat: Double,
        centerLng: Double,
        count: Int = 3,
        minRadiusMeters: Double = 75.0,
        maxRadiusMeters: Double = 350.0,
        maxAttempts: Int = 25
    ): List<PerimeterSpot> = withContext(Dispatchers.IO) {
        val spots = mutableListOf<PerimeterSpot>()
        val seenPanoIds = mutableSetOf<String>()
        var attempts = 0

        while (spots.size < count && attempts < maxAttempts) {
            attempts++
            val (randLat, randLng) = randomPointInRing(
                centerLat = centerLat,
                centerLng = centerLng,
                minRadiusMeters = minRadiusMeters,
                maxRadiusMeters = maxRadiusMeters
            )
            val result = fetchStreetViewMetadata(randLat, randLng) ?: continue
            if (seenPanoIds.add(result.panoId)) {
                spots.add(
                    PerimeterSpot(
                        id = "perimeter_${spots.size + 1}_${result.panoId}",
                        name = "Nearby Spot #${spots.size + 1}",
                        panoId = result.panoId,
                        targetLat = result.lat,
                        targetLng = result.lng
                    )
                )
            }
        }
        spots
    }

    private fun randomPointInRing(
        centerLat: Double,
        centerLng: Double,
        minRadiusMeters: Double,
        maxRadiusMeters: Double
    ): Pair<Double, Double> {
        val angle = Random.nextDouble(0.0, 2.0 * Math.PI)
        val distance = sqrt(
            Random.nextDouble() * (maxRadiusMeters * maxRadiusMeters - minRadiusMeters * minRadiusMeters) +
                    minRadiusMeters * minRadiusMeters
        )
        val dLat = (distance * cos(angle)) / 111_320.0
        val dLng = (distance * sin(angle)) / (111_320.0 * cos(Math.toRadians(centerLat)))
        return (centerLat + dLat) to (centerLng + dLng)
    }

    private data class MetadataResult(
        val panoId: String,
        val lat: Double,
        val lng: Double
    )

    private fun fetchStreetViewMetadata(lat: Double, lng: Double): MetadataResult? {
        val apiKey = BuildConfig.MAPS_API_KEY
        if (apiKey.isBlank()) {
            Log.e(TAG, "MAPS_API_KEY is blank")
            return null
        }

        val urlString =
            "https://maps.googleapis.com/maps/api/streetview/metadata" +
                    "?location=$lat,$lng&radius=100&source=outdoor&key=$apiKey"
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 5000
        }

        return try {
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                val err = connection.errorStream?.bufferedReader()?.use { it.readText() }
                Log.e(TAG, "HTTP $code: $err")
                return null
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val status = json.optString("status")
            if (status != "OK") {
                if (status != "ZERO_RESULTS") {
                    Log.w(TAG, "Status=$status msg=${json.optString("error_message")}")
                }
                return null
            }

            val panoId = json.optString("pano_id")
            val location = json.optJSONObject("location") ?: return null
            if (panoId.isBlank()) return null

            MetadataResult(
                panoId = panoId,
                lat = location.getDouble("lat"),
                lng = location.getDouble("lng")
            )
        } catch (e: Exception) {
            Log.e(TAG, "Metadata request failed: ${e::class.simpleName}: ${e.message}")
            null
        } finally {
            connection.disconnect()
        }
    }
}