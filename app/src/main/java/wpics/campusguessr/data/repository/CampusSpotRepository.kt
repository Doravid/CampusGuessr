package wpics.campusguessr.data.repository

import wpics.campusguessr.config.GameConfig
import wpics.campusguessr.data.model.CampusSpot

class CampusSpotRepository {
 private val allSpots = listOf(
  CampusSpot(
   id = "spot_1",
   name = "Campus Police",
   imageResId = wpics.campusguessr.R.drawable.police,
   targetLat = 42.273582,
   targetLng = -71.805454,
//   hintText = "N/A"
  ),
  CampusSpot(
   id = "spot_2",
   name = "Unity Parking Lot",
   imageResId = wpics.campusguessr.R.drawable.unity_parking,
   targetLat = 42.274367,
   targetLng = -71.805913,
//   hintText = "N/A"
  ),
  CampusSpot(
   id = "spot_3",
   name = "Brick",
   imageResId = wpics.campusguessr.R.drawable.brick,
   targetLat = 42.273724,
   targetLng = -71.810062,
//   hintText = "Brick"
  ),
  CampusSpot(
   id = "spot_4",
   name = "Goat",
   imageResId = wpics.campusguessr.R.drawable.goat,
   targetLat = 42.273767,
   targetLng = -71.809212,
//   hintText = "Da Goat"
  ),
  CampusSpot(
   id = "spot_5",
   name = "Chem",
   imageResId = wpics.campusguessr.R.drawable.goddard,
   targetLat = 42.275470,
   targetLng = -71.808167,
//   hintText = "Good Luck"
  )
 )

 fun getAllSpots(): List<CampusSpot> = allSpots

 fun getRandomRoundSpots(count: Int = GameConfig.ROUNDS_PER_GAME): List<CampusSpot> {
  return allSpots.shuffled().take(count)
 }
}