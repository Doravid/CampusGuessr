// David Peterson + Thanh Ho
package wpics.campusguessr.data.model

import androidx.annotation.DrawableRes
data class CampusSpot(
    val id: String,
    val name: String,
    val imageResId: Int?,
    val targetLat: Double,
    val targetLng: Double,
    val panoId: String? = null
)