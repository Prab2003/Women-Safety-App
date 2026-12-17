# Sentinel: Women Safety App

An Android app for emergencies. Press SOS (or shake the phone) and it texts your trusted contacts a Google Maps link to where you are. It can also call your emergency contacts one after another.

Built in Java with Android Studio as a Mobile Application Development (MAD) lab project.

## Features

- **SOS message:** one tap sends "I am in danger! My current location is: *Google Maps link*" to every trusted contact.
- **Shake for SOS:** optional. With the switch on, shaking the phone hard sends the same SOS. The setting stays saved after you close the app.
- **Call all emergency contacts:** goes through your emergency list one person at a time. Before each call it asks Call, Skip or End Sequence, and when you come back from a call it moves on to the next person.
- **Choose a contact to call:** pick one person from the emergency list and call them directly.
- **Two contact lists:** trusted contacts get the SOS text, emergency contacts get the calls. Both can be added, edited and deleted inside the app.
- Everything is stored on the phone. No account and no server.

## How it works

**Location.** The SOS uses `FusedLocationProviderClient.getLastLocation()` from Google Play services. The latitude and longitude go into a `maps.google.com/maps?q=lat,lng` link, and the message is sent to each trusted contact with `SmsManager`.

**Shake detection.** `MainActivity` listens to the accelerometer at `SENSOR_DELAY_UI`. For every reading it takes the magnitude `sqrt(x² + y² + z²)`, adds the change since the previous reading to a value that decays by 10% each step, and triggers the SOS when that value goes above 15 (`SHAKE_THRESHOLD`). A phone lying still stays near zero, so it takes a real shake to cross the threshold.

**Calls.** Calls use an `ACTION_CALL` intent. For the call sequence the app keeps the list and the position of the next contact, and `onResume()` continues with the next one when you return from the dialer.

**Storage.** Contacts are saved in `SharedPreferences` (`WomenSafetyPrefs`) as `Name - Number` strings, with one set for trusted contacts and one for emergency call contacts. The shake switch is saved there too.

## Permissions

| Permission | Used for |
|---|---|
| `SEND_SMS` | sending the SOS text |
| `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` | getting the location for the Maps link |
| `CALL_PHONE` | calling emergency contacts directly |
| `INTERNET` | the background video on the home screen |

SMS and location permissions are requested the first time you press SOS, and call permission the first time you use a call button.

## Tech stack

- Java 11, Android SDK (minSdk 24, so Android 7.0 and up; targetSdk 36)
- Material Components (MaterialButton, SwitchMaterial, FloatingActionButton) and ConstraintLayout
- Google Play services Location 21.0.1
- Gradle with the Kotlin DSL

## Project structure

```
app/src/main/
├── AndroidManifest.xml
├── java/com/example/womensafetyapp/
│   ├── MainActivity.java               SOS, shake detection, calling
│   ├── ContactsActivity.java           trusted contacts (SOS messages)
│   └── EmergencyContactsActivity.java  emergency call contacts
└── res/
    ├── layout/                         main screen and the two contact screens
    └── color/                          button tints for the SOS and call buttons
```

## Running it

1. Clone the repo and open it in Android Studio. Use a recent version, since the project compiles against SDK 36.
2. Let Gradle sync, then run it on a real phone with a SIM card. SMS and calls don't work on most emulators, and an emulator often has no last known location.
3. Add people under **Manage Contacts** (they get the SOS text) and **Add Emergency Contact** (they get called).
4. Press **SOS** and allow SMS and location. Once the permissions are granted the SOS is sent right away, so for a first test add only your own number as a trusted contact.
5. Turn on **Shake for SOS** if you want the shake trigger.

## Known limitations

- Shake detection only runs while the app is open on screen, because the sensor listener stops in `onPause()`. Running it in the background would need a foreground service.
- The SOS uses the last known location. If the phone has no recent location fix, the SOS is not sent and the app shows a message instead.
- There is no cooldown after a shake, so one long shake can send the SOS more than once.
- After granting call permission for the first time, the call button has to be pressed again.

## Ideas for later

- Keep shake detection running in a foreground service
- Send live location updates for a few minutes after an SOS
- Pick contacts from the phone's address book instead of typing them in
- Add a loud alarm and a flashlight strobe option
