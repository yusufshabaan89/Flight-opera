# Flight Lookup for Android — private automatic login edition (v1.1)
Native Java Android project, using the real EgyptAir OPERA "Flight Information By Station" Web Forms report over HTTPS. Not an official EgyptAir application.

## Use
1. Open the app, enter a three-letter IATA station (CAI is the editable default), and select the date.
2. Tap **Get flights**. The app automatically signs in using the credentials supplied for this private build, if the OPERA session is not already authenticated. No login screen is shown. Failed sign-in stops without repeated attempts.
3. The app uses Departure, All (domestic and international), station local time, 0000–2359 and always enables **Display Booked PAX**. Other report switches remain off.
4. The table displays exactly STD, REG and Booked, in the report's original order. Booked remains an unmodified cabin-coded string (e.g. 012C080Y, synthetic example). An empty field is rendered as a dash, not a numeric zero.
5. Reset session clears local portal cookies. When the session expires, the next search signs in again automatically.

## Build an APK
Requirements: Android Studio, JDK 17+, Android SDK Platform 35, Android Gradle Plugin 8.7.3, Gradle 8.9. The source archive does not include a downloaded Gradle wrapper or Android SDK. The app uses only Android platform APIs; no third-party runtime libraries.

* Extract the project, then open the `OperaFlightLookup` folder in Android Studio.
* Install SDK 35 via SDK Manager and select JDK 17 for Gradle. Configure a local Gradle 8.9 installation if Android Studio requests a Gradle distribution.
* Sync the project. Select Build > Build Bundle(s) / APK(s) > Build APK(s) (menu names can vary by IDE version).
* Alternatively, with Gradle 8.9 installed and ANDROID_HOME or local.properties set: `gradle :app:assembleDebug`.
* The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. Install it on an authorized Android 6.0+ test device.
* For a long-term distributed build, generate a securely signed release APK. Keep the same application ID and signing key for subsequent upgrades; never distribute the signing key.

## Verification and limits
The actual OPERA login and a CAI / 01DEC26 report search were verified in a browser. The report had the expected fields, a 13-cell data layout, and the requested three columns. The parser and report input actions have automated fixture tests: run `node tests/report.test.js` and `node tests/login.test.js`.
The Android SDK, Gradle, and emulator were not available in the creation environment; this source project has not been compiled or tested on an Android device. Test automatic login, a new search, session expiry, network failure, and blank Booked entries on a device before operational use. A missing table cannot be verified as zero flights, so the app shows a clear error.

## Data protection
IMPORTANT: The supplied OPERA credentials are embedded at the user's explicit request in PortalCredentials.java and will be extractable from a built APK. Keep both source and APK private; never publish, upload to an app store or share them. Rotate credentials if exposed. No password is printed to the UI or application logs. Login uses only the authorized first-party HTTPS login form and refuses cross-origin, GET, or unexpected redirect destinations. The app does not send credentials to an app backend and does not save report data to disk intentionally. It relies on OPERA's first-party WebView session cookies. HTTPS certificate errors are blocked, main-frame navigation is restricted to the OPERA login/report paths, and no JavaScript-to-native bridge is installed. App backup and screenshots/recents previews are disabled. No analytics, external backend, live data in fixtures, or background polling. The code is a client-side convenience viewer, not a replacement for the authoritative report. Deploy only if approved by the employer/portal administrator.
