# Campus Guessr

## Names
Thanh Ho and David Peterson

## Project Idea

Campus Guessr is an exploration based game for WPI students (or faculty), incoming freshmen, and campus visitors who want to learn the layout of WPI through exploration and a whimsical games rather than looking at a (boring)  map. 
Players are shown a wide photo of a campus landmark and must walk to that spot on foot, where their physical GPS distance determines their score. 

The app applies Ubiquitous Computing principles by using implicit physical context instead of constant manual input:
- The users speed is monitored for cheating detection.
- Standing still at a destination can automatically submit a guess without touching the screen.
- Foreground service keeps sensing active in the periphery while the phone stays locked in the user's pocket while they walk.

## Plan for the Requirements
### Hardware Sensors:
- **GPS:** Tracks latitude, longitude, accuracy, and instantaneous speed. Gives the distance to the target location for used for scoring and detects if the user is  using a vehicle to travel
- **Accelerometer, Gyroscope:** Used together to determine if the user is currently moving or not. (For the auto-submit feature)
- **Magnetometer:** Used to give the user a hint. e.g for 5 seconds give them a hotter or colder signal while they rotate their phone so they know the rough direction of the location. 
### Virtual Sensors:
- **Google Maps:** Used to generate new locations (e.g an image and a coordinate) in areas that do not have pre-generated levels. Will be used to get street view image from near the player, which then have to find / walk to.
### **Background Task:**
- `CampusTrackingService` runs as a `ForegroundService` during active rounds. It keeps GPS and linear acceleration active when the screen is locked, updates a persistent notification with current round progress and the 10-second stillness countdown.
### **Storage:**
- **Room:** Stores persistent guess and sensor event history (`id`, `timestamp`, `spotName`, `distanceMeters`, `score`, `submissionType`, and `vehicleFlagged`). This way users can go back and see how good their past guesses were. 
- **Preferences DataStore:** Stores persistent app settings (`isDarkMode`, `isSmartSubmitEnabled`, and `stillnessThresholdSeconds`).


## Risks and Hidden Costs
### Technical Challenges:
Reliable GPS accuracy and stillness detection outdoors between campus buildings. It can often get to be inaccurate up to 30 meters, which is pretty big since being 30 meters away can reduce your score by a lot.
Tuning the auto-submit has  tremor while holding a phone can reset the 0.35 m/s² stillness timer if the threshold is too strict.
### Permissions
- `ACCESS_FINE_LOCATION` and `ACCESS_COARSE_LOCATION`: Required for round scoring and speed anti-cheat. Fine location is mandatory for gameplay.
- `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_LOCATION`: Required on Android 14+ to keep location tracking active with the screen locked.
- `POST_NOTIFICATIONS`: Required to display the ongoing foreground service notification.
### How we test it 
We have a physical Pixel 8a running android 17. We have/can test it both indoors and outdoors walking across WPI campus. 
To test it, we just load in onto the phone. Go to the center of campus and then play a few rounds of the game. 
With auto-submit turned on for half of them.


## Progress Table

| Requirement                                                       | Status      | What Remains                                                                                                                     | Owner |
|-------------------------------------------------------------------|-------------|----------------------------------------------------------------------------------------------------------------------------------|-------|
| Project Setup, Dependencies & KSP Config                          | Done        | Complete.                                                                                                                        | David |
| Custom WPI Theme & Dark Mode (DataStore)                          | Done        | Complete.                                                                                                                        | David |
| Adaptive 5-Tab Navigation Shell (`NavigationSuiteScaffold`)       | Done        | Complete.                                                                                                                        | Thanh |
| Room Database & History Screen                                    | Done        | Complete.                                                                                                                        | David |
| Campus Photo Dataset & Exponential Scoring (`GameConfig`)         | In progress | We currently only have 5 locations. More should be added in the final version.                                                   | David |
| GPS Tracking                                                      | Done        | Complete.                                                                                                                        | David |
| Linear Acceleration Stillness & Compass                           | Done        | Complete.                                                                                                                        | Thanh |
| Foreground Service & Auto Submit                                  | In Progress | We need to tune the stillness detection more and incorperate the gyro sensor more. It is a bit finicky as it is now.             | David |
| Dashboard Gameplay Loop + Location Accuracy Message / Sensor Data | Done        | Complete.                                                                                                                        | David |
| Context Logic Screen                                              | In progress | Update text to reflect 2D touch panning instead of gyroscope auto-panning.                                                       | Thanh |
| Privacy by Design Screen                                          | Done        | Complete.                                                                                                                        | Thanh |
| Settings Screen (Persistent Toggles & Grader Trigger)             | In Progress | We still need a setting for how long auto-submit should take before it submits.                                                  | Thanh |
| Google Maps Integration                                           | Not started | Integrate Maps to Generate new locations dynamically using google maps API to fetch  street view images.                         | Both  |
| Phone Rotation & Configuration Change Handling                    | Not started | Preserve UI state after recomposition and create usable layouts for landscape.                                                   | Both  |
| Permissions Error Handling                                        | In progress | Handle permission denials. Explain why fine location is required. Open Android App Settings. Add disabled notifications warning. | Thanh |

## How to Use
Testing the entire app could be difficult without going outside and walking around, but most functionality can be verified indoors:

- **Sensors:** Start a game in the **Dashboard** to start a round of the game. It should display GPS accuracy (human-readable), speed, linear acceleration, and compass heading.
- **Smart Auto-Submit:** Enable **Smart Auto-Submit (10s Still)** on the **Settings** tab, start a round on the **Dashboard**, and keep the phone still on a flat surface for 10 seconds. It will automatically submit your current location and log a `SMART_AUTO` entry in **History**.
- **Distance / Scoring:** You can submit your current location from indoors (for example, from Unity Hall when the target is the Quad), then measure the real distance between your location and the target on Google Maps to compare against the distance and score calculated by the app. (basically you can not move and if you are campus you should get some score between 0 and 5000 for any location.)

## References and Resources
- https://developer.android.com/develop/sensors-and-location/location/retrieve-current
- https://www.geoguessr.com/ for a lot of inspiration
