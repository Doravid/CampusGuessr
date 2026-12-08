# CampusGuessr

## VIDEO IN CASE THE MP4 DOESN'T WORK
So, for some reason the video seems to not work when I try to view it on some devices so here is a link to the video in google drive:
https://drive.google.com/file/d/1wZqLE79OgSwmjdoNNWIkwtPTEQztUtbO/view?usp=sharing

## Team Members and Contributions
Team of two: Thanh Ho and David Peterson

### David Peterson
- Project setup and KSP configuration
- WPI custom theme and DataStore dark mode
- Room database and History screen
- WPI campus photo dataset and exponential scoring (`GameConfig`)
- GPS tracking (`LocationClient`), Dashboard gameplay loop and sensor readouts
- Foreground service stillness tuning (`GameSessionManager`, `CampusTrackingService`), Google Maps integration, and landscape layout testing

### Thanh Ho
- Adaptive 5-tab navigation shell (`NavigationSuiteScaffold`)
- Linear acceleration stillness and compass hint sensing (`MotionSensing`)
- Context Logic and Privacy by Design screens
- Settings screen with configurable auto-submit delay slider
- Google Maps and Nearby Street View Perimeter Mode (`PerimeterSpotGenerator`)
- Rotation state preservation
- Permission error handling with Android App Settings redirect

## How CampusGuessr Fits Ubiquitous Computing
CampusGuessr moves gameplay off the screen and into physical space so WPI students, incoming freshmen, and visitors learn campus and nearby surroundings by walking instead of staring at a static map.
CampusGuessr's new local Google Maps mode encourages people across the globe to go outside, walk around, and get to know their community better.
Rather than requiring constant button taps, the app relies on implicit physical context: GPS position and speed evaluate guesses and flag vehicle travel, linear acceleration detects when a player arrives and stands still to trigger hands-free Smart Auto-Submit, and a foreground service keeps sensing active in the periphery while the phone stays locked in the player's pocket.
This reduces screen distraction while walking outdoors and turns everyday movement into the primary input mechanism.

## How Sensors Assist the User

### Hands-Free Guess Submission
Combining GPS fixes with linear acceleration stillness lets players walk to a landmark, stop, and have their guess submitted automatically without unlocking or tapping the screen.

### 10-Second Compass Hint
Combining device orientation with GPS target bearing gives players a 10-second directional compass toward the landmark, attaching a hint flag to the round and multiplying the score by `0.9`.

### GPS Confidence Feedback
Real-time location accuracy is translated into clear tiers (Good, Okay, Poor) so players know whether their GPS fix is reliable before submitting.

### Fair Play Detection
Instantaneous GPS speed flags vehicle travel automatically so walking scores remain fair.

### Play Anywhere
Using the player's live GPS fix with the Google Street View Metadata service generates new outdoor targets within a chosen perimeter, allowing gameplay outside the WPI campus.

## Where Each Sensor Is Used

### Hardware Sensors (3)

#### GPS (`sensor/LocationClient.kt`, `sensor/GameSessionManager.kt`, `ui/screens/dashboard/DashboardViewModel.kt`)
Uses `FusedLocationProviderClient` with `Priority.PRIORITY_HIGH_ACCURACY` to stream latitude, longitude, accuracy (meters), and speed (m/s). Computes Haversine/geodesic distance to the target via `Location.distanceBetween` for scoring, provides bearing for the compass hint, and checks speed for anti-cheat flagging.

#### Linear Accelerometer / Accelerometer (`sensor/MotionSensing.kt`)
Reads `TYPE_LINEAR_ACCELERATION` (with fallback to `TYPE_ACCELEROMETER` if unavailable) to compute acceleration magnitude without gravity. Tracks continuous stillness duration to drive Smart Auto-Submit.

#### Magnetometer & Rotation Vector / Orientation (`sensor/MotionSensing.kt`, `ui/screens/dashboard/DashboardScreen.kt`)
Computes device azimuth (0° to 360° compass heading) and bearing toward the active target, displayed live on the Dashboard sensor readout and used to point the 10-second Compass Hint arrow toward the target.

### Virtual Sensor (1)

#### Google Maps SDK & Street View Static API (`data/model/PerimeterSpotGenerator.kt`, `ui/screens/dashboard/DashboardScreen.kt`)
Queries the Street View Metadata endpoint using the user's current GPS coordinates to locate valid outdoor 360° panoramas within a 150m to 600m perimeter, snapping targets to public roads. Also renders interactive `GoogleMap` result and summary views with guess pins, target pins, and distance polylines.

## Background Task

### File / Class
`sensor/CampusTrackingService.kt` (coordinated by `sensor/GameSessionManager.kt`, `ForegroundService` declared with `android:foregroundServiceType="location"` in `AndroidManifest.xml`).

### Behavior When App Is Closed or Locked
Starts when a round begins and maintains an ongoing notification showing the current round and live tracking status so location updates and stillness monitoring continue while the screen is locked or the app is backgrounded. Tapping the notification opens the Dashboard, and the service stops automatically between rounds and when the final round finishes.

### How to Verify Within 1 to 2 Minutes
1. Open Settings, enable Smart Auto-Submit, and set Auto-Submit Delay to `5s`.
2. Open Dashboard and start a game (grant Precise Location and Notifications).
3. Pull down the notification shade to see the active CampusGuessr foreground tracking notification.
4. Lock the screen or press Home, set the phone flat on a table for 5 seconds, then reopen the app to see the round completed with a `SMART_AUTO` entry recorded in History.

## Persistence
Both storage layers persist across full app restarts:

### Room (`data/local/GuessHistoryDao.kt`, `data/local/GuessHistoryEntity.kt`, `data/local/AppDatabase.kt`)
Stores timestamped round history (`id`, `timestamp`, `spotName`, `distanceMeters`, `score`, `submissionType`, `vehicleFlagged`, and `hintUsed`). Displayed as a persistent list on the History tab.

### Preferences DataStore (`data/local/UserPreferencesRepo.kt`, store name `user_prefs`)
Stores user settings (`isDarkMode`, `isSmartSubmitEnabled`, and `stillnessThresholdSeconds` from 1s to 30s). Managed on the Settings tab and applied across the app.

## Running and Testing on a Physical Device

### API Keys (`local.properties`)
This project uses one Google Cloud API key stored in `local.properties` (included with the submission, not hardcoded in Kotlin):
- Key name in `local.properties`: `MAPS_API_KEY`
- Enabled Google Cloud services:
    - Maps SDK for Android (renders round result maps, game summary maps, and interactive Street View panoramas)
    - Street View Static API (used for free outdoor metadata lookups in Nearby Street View Mode)

### Step-by-Step Usage
1. Open the app on a physical Android 15+ (API 35) device. Tap Start 3-Round WPI Game or switch the mode chip to Nearby Street View and adjust the Search Radius slider (150m to 600m). Grant Precise Location and Notifications. Denying Precise Location twice opens a dialog with an Open Settings button that launches Android App Settings. Denying Notifications shows a warning dialog and persistent banner explaining that background tracking is disabled.
2. During a round, drag the WPI photo (or tap Full Screen) or pan/zoom the 360° Street View panorama. Walk to the location while monitoring live GPS accuracy, speed, linear acceleration, and heading on the Dashboard. Tap Compass Hint to get a 10-second directional compass toward the target (which attaches a hint flag and multiplies your round score by `0.9`).
3. Tap Submit Guess manually, or enable Smart Auto-Submit in Settings, choose a delay (1s to 30s), and hold the phone still until the progress bar fills.
4. After each round, inspect the Google Map showing your guess pin (blue), target pin (red), and distance polyline. After Round 3, review the full game map summary and tap Play Again or Change Mode.
5. Rotate the phone to landscape during gameplay, round results, game summary, and Settings to verify dual-pane layouts and preserved state. Toggle Dark Mode in Settings and restart the app to verify persistence.

## Testing and Limitations

### Real-World Device Tests (Physical Pixel 8a & Moto G)

#### 1. Outdoor WPI Campus Walk (Manual & Auto-Submit)
- Action: Started a 3-round WPI game in the center of campus with Smart Auto-Submit set to 10s, locked the phone while walking between landmarks, and stood still at the destination.
- Expected: Foreground service stays active while locked, GPS accuracy stays under 10m outdoors, and standing still submits the guess automatically.
- Actual: Foreground tracking stayed active and submitted guesses automatically once stationary. Holding the phone in hand occasionally reset the timer due to slight hand movement until the phone was held steady.

#### 2. Indoor Desk Verification (Stillness, Compass Hint & Scoring)
- Action: Enabled Smart Auto-Submit at 5s inside an academic building, tapped the 10-second Compass Hint, placed the phone flat on a desk, and compared the reported distance against Google Maps.
- Expected: Compass arrow points toward the target, stillness timer completes in 5 seconds, logs a `SMART_AUTO` entry with the hint flag in History, and calculates distance consistent with GPS coordinates.
- Actual: Auto-submit triggered reliably at 5 seconds with the `0.9x` score multiplier and persisted in Room across app restarts. Indoor GPS accuracy degraded to 15m to 30m, which shifted calculated distances by roughly 20m.

#### 3. Nearby Street View Perimeter Mode & Rotation
- Action: Selected Nearby Street View Mode with a 300m radius, generated 3 outdoor Street View targets around the phone's current location, and rotated the device between portrait and landscape mid-round.
- Expected: Three outdoor panoramas load with street labels and navigation disabled, and rotating preserves the active round without resetting progress.
- Actual: Targets snapped to nearby public roads and loaded in 360° Street View. Landscape switched cleanly into side-by-side layout while keeping round state and pan/UI state intact.

### Context Logic Thresholds and Rules
- Stillness Acceleration Threshold (`0.95 m/s²`): Chosen empirically on a physical device so minor sensor noise and natural standing micro-movements do not endlessly reset the timer, while normal walking immediately exceeds the threshold.
- Stillness Duration (`1s` to `30s`, default `10s`): Configurable in Settings so players can pick a quick submission for testing or a longer delay outdoors to avoid accidental submissions at crosswalks.
- Compass Hint (`10s` duration, `0.9x` score multiplier): Shows the true-north relative direction to the target for 10 seconds, attaches `hintUsed` to the round, and multiplies the round score by `0.9`.
- Vehicle Anti-Cheat Speed (`7.5 m/s`, ~16.8 mph): Chosen above brisk running speed so sprinting on foot is never flagged, while bikes, scooters, and cars trigger the vehicle warning.
- GPS Accuracy Tiers (`< 10m` Good, `10m to 20m` Okay, `> 20m` Poor): Reflects typical consumer phone GPS performance outdoors versus indoors.
- Scoring Curve: Full `5000` points within `15m` (`FULL_SCORE_RADIUS_M`) to absorb normal outdoor GPS drift, decaying exponentially with distance beyond 15m.

### False Alarms, Misses, and Future Improvements
- False Alarms: Stopping at a traffic light or tying a shoe with Smart Auto-Submit enabled can trigger an unintended submission if the delay is short. Brief GPS multipath jumps near tall brick buildings can momentarily spike speed above 7.5 m/s.
- Misses: Hand tremor while holding the phone can prevent the stillness timer from reaching the threshold. In rural or pedestrian-only areas without Google Street View coverage, Nearby Mode may find fewer than 3 spots at smaller radii.
- With More Time: Require sustained speed above 7.5 m/s for 3 consecutive seconds before flagging vehicle travel, fuse gyroscope angular velocity and GPS data with linear acceleration for steadier in-hand stillness detection, and expand the local WPI landmark dataset.

## What Changed Since FP_1
- Google Maps Integration: Added interactive `GoogleMap` views to `RoundResultCard` and `GameSummaryCard` with guess pins, target pins, and distance polylines.
- Nearby Street View Perimeter Mode: Built `PerimeterSpotGenerator` and `StreetViewSpotViewer` so players can generate 3 random outdoor Street View targets within a 150m to 600m radius anywhere, plus a Change Mode button on the summary screen.
- 10-Second Compass Hint: Added a compass hint button that fuses `TYPE_ROTATION_VECTOR` heading with GPS bearing for 10 seconds, multiplies round score by `0.9`, and saves a `hintUsed` flag in Room.
- Configurable Auto-Submit Delay & Session Sync: Added a 1s to 30s slider in Settings persisted via DataStore and coordinated active-round tracking across `GameSessionManager` and `CampusTrackingService`.
- Rotation & Adaptive Layouts: Preserved UI state across configuration changes using `rememberSaveable` and added landscape dual-pane layouts for gameplay, round results, and game summary, plus scrollable inset-safe Settings.
- Permissions Error Handling: Added an explanation dialog with a direct Android App Settings redirect for repeated `ACCESS_FINE_LOCATION` denials, plus a notification warning dialog and banner.
- Documentation & Viewer Polish: Updated `ContextLogicScreen` and `PrivacyScreen` to reflect 2D touch panning, full-screen photo inspection, live sensor readouts, the 10-second Compass Hint, and configurable auto-submit.

## References and Resources
- Android Developers: Location Services (`FusedLocationProviderClient`) - https://developer.android.com/develop/sensors-and-location/location/retrieve-current
- Android Developers: Foreground Services & Location Types - https://developer.android.com/develop/background-work/services/foreground-services
- Android Developers: Room Persistence Library & Preferences DataStore - https://developer.android.com/topic/libraries/architecture/datastore
- Google Maps Compose Library (`maps-compose` 6.12.2) & Street View Static API - https://developers.google.com/maps/documentation/android-sdk/maps-compose
- GeoGuessr (game concept inspiration) - https://www.geoguessr.com/