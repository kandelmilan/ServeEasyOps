# ServeEasy Ops

ServeEasy Ops is one Android app: a Kotlin/Jetpack Compose host with an embedded Flutter service catalogue. Login, bookings, staff location sharing and the Flutter service catalogue work against the shared local mock API. Bookings are cached locally and status changes can be queued offline. Google Maps and Firebase use project credentials; maps and FCM were checked on an Android phone.

## Toolchain

- Flutter 3.47.6; Flutter module generated with the official add-to-app template
- Android SDK 36, target SDK 35, minimum SDK 26
- JDK 25 and Gradle wrapper 9.3.1 (system JDK 27 cannot run the generated Flutter Groovy script)
- Node 26 and npm for the mock server

Create an ignored `local.properties` in the root:

```properties
sdk.dir=/path/to/Android/sdk
flutter.sdk=/path/to/flutter
```

## Run the mock API

```sh
cd mock_server
npm ci
npm start
```

The server listens on `127.0.0.1:3000`; Android emulators reach it at `http://10.0.2.2:3000/`. Keep it running while using the mock app. Demo accounts:

| Role | Email | Password |
| --- | --- | --- |
| ADMIN | `admin@serveeasy.test` | `admin@123` |
| STAFF | `staff@serveeasy.test` | `staff@123` |
| Rejected role | `guest@serveeasy.test` | `guest123` |

These are local demonstration credentials only. The mock server signs short-lived development JWTs. It is not a production backend.

## Deploy the mock API to Vercel

The current demo API is at **https://mockserver-orcin-psi.vercel.app/**. Its generated ADMIN and STAFF passwords are saved only on this Mac in the ignored `mock_server/.env.demo-credentials` file. Share a password privately with a tester; do not commit that file.

The hosted demo uses the same routes as the local server. Vercel functions do not keep one shared memory state, so connect an **Upstash Redis** database to the Vercel project. The server will refuse to start on Vercel until Redis and the demo secrets are configured.

1. Sign in with `npx vercel login`. Link the repository root to the existing `mock_server` Vercel project and deploy from the repository root. The project's Root Directory is `mock_server`, and Vercel runs the exported Node server in `mock_server/server.js`. The repository deploy command uses `npx`, so a global Vercel installation is not required.
2. In the Vercel project, open **Storage → Create Database → Upstash Redis** and connect it to this project. Confirm the project has `KV_REST_API_URL` and `KV_REST_API_TOKEN` in **Settings → Environment Variables**. Direct Upstash credentials named `UPSTASH_REDIS_REST_URL` and `UPSTASH_REDIS_REST_TOKEN` also work.
3. In the same Environment Variables page, add `MOCK_JWT_SECRET` (a long random value), `ADMIN_PASSWORD`, and `STAFF_PASSWORD` (strong, different passwords). Apply them to Production. Do not put these values in Git or in the Android source.
4. Run `npx vercel --prod` from the repository root after the variables are set. Open `https://YOUR-PROJECT.vercel.app/health`; it should return `{"ok":true}`. A failed health check means the deployment or Redis configuration needs attention.
5. Build the Android **staging** APK with that URL. The trailing `/` is required:

```sh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew :app:assembleStagingDebug -PstagingBaseUrl=https://mockserver-orcin-psi.vercel.app/
adb install -r app/build/outputs/apk/staging/debug/app-staging-debug.apk
```

To install without a USB connection, open the [hosted test APK](https://guftqcqisnlhukzu.public.blob.vercel-storage.com/serveeasy-ops-staging-debug.apk) on an Android phone, download it, and allow installation from the browser or Files app when prompted. This is a public, debug-signed APK for testing; the link can be shared with testers. The phone needs internet access, but the Mac does not need to run the local server. Share demo passwords separately, not in the download link or repository.

Sign in with `admin@serveeasy.test` or `staff@serveeasy.test` and the generated password. The Flutter catalogue inside Android uses the same URL. For Flutter alone on an iPhone, run `flutter run --dart-define=API_URL=https://mockserver-orcin-psi.vercel.app/` inside `flutter_catalogue/`.

This is a test server with seeded bookings, not a production service. Redis keeps the demo state across Vercel function instances; `POST /__test/reset` restores the seed. Hosted WebSocket clients check Redis every five seconds for booking changes. The demo storage uses a single JSON state value, so avoid simultaneous edits from several testers. The server records the latest test locations and device tokens; use test accounts and reset it after testing.

## Build and verify

```sh
cd flutter_catalogue
flutter pub get
flutter analyze
flutter test
cd ../mock_server
npm ci
npm test
cd ..
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew :app:assembleMockDebug :app:assembleStagingDebug
./gradlew :app:testMockDebugUnitTest
./gradlew :app:ktlintCheck
./gradlew :app:lintMockDebug :app:compileMockDebugAndroidTestKotlin
```

Install `app/build/outputs/apk/mock/debug/app-mock-debug.apk` on an emulator to use the local API. The staging flavor defaults to the deployed demo API, so `./gradlew :app:assembleStagingDebug` creates an APK that can sign in over the internet. Override it with `-PstagingBaseUrl=https://your-host/` when using another deployment. The mock flavor permits cleartext HTTP only for local development.

For a physical Android phone on the same Wi-Fi, start the server with `HOST=0.0.0.0 npm start` and build with `-PmockBaseUrl=http://YOUR_COMPUTER_LAN_IP:3000/`. Allow the server through the computer firewall. The default `10.0.2.2` address works only in an Android emulator.

For a phone connected by USB, keep `npm start` running and use USB port forwarding instead of a Wi-Fi address:

```sh
adb reverse tcp:3000 tcp:3000
./gradlew :app:assembleMockDebug -PmockBaseUrl=http://127.0.0.1:3000/
adb install -r app/build/outputs/apk/mock/debug/app-mock-debug.apk
```

Keep the USB cable connected while using this build. Re-run `adb reverse tcp:3000 tcp:3000` after reconnecting the phone.

To display Google Maps, add `mapsApiKey=YOUR_RESTRICTED_KEY` to the ignored root `local.properties` and rebuild. You can also pass `-PmapsApiKey=YOUR_RESTRICTED_KEY` for a single build. The key is inserted into the Android manifest; restrict it to the app package and signing certificate in Google Cloud. Without it, location sharing still works but the map area explains that a key is needed. The map shows markers for today's bookings with coordinates: orange pending, blue confirmed, green in progress, purple completed and red cancelled. Tap a marker to open its booking. Staff can start sharing for an in-progress booking; the map also provides a Stop sharing button. ADMIN accounts can view the map but cannot post staff locations.

The map asks the phone for its current position and centers there when a location fix is available; the blue dot is the phone's estimated position, and its accuracy depends on the device and permission granted. The location button on the map can center it again. The direct Map tab loads today's booking locations and falls back to saved booking locations when persisted demo data has an older date. Starting sharing for a booking sends the staff phone's latitude and longitude to the mock API about every 60 seconds while the foreground service runs. Sharing stops when the booking is completed or cancelled, or when staff taps Stop sharing. The local mock API keeps these updates in memory; the Vercel deployment keeps them in Redis. It does not display a staff tracking route. Booking markers show the customer's seeded address coordinates, which are separate from the staff phone's position.

If the map area is blank even though a key is configured, check the key in Google Cloud Console under **APIs & Services → Credentials**. For the current debug APK, its Android application restriction must include package `com.serveeasy.ops` and SHA-1 `B4:56:9F:17:E1:F5:1C:5B:30:38:8C:57:DD:D4:30:BA:43:38:EB:50`. Enable **Maps SDK for Android** for the same Google Cloud project and link an active billing account. If the key has API restrictions, allow **Maps SDK for Android**. The map rendered tiles and booking markers on the connected phone after the Cloud settings were corrected. Rebuild only if you change `mapsApiKey` in `local.properties`. A release APK uses a different signing fingerprint.

For Firebase, put the real, ignored `app/google-services.json` from your Firebase project in place and rebuild. The Google Services and Crashlytics plugins apply only when that file exists. Send a data message with `type=booking.created` or `type=booking.cancelled` and `bookingId=<id>` to route it through the corresponding Android notification channel. The app schedules a booking refresh and tapping the notification opens the booking. Android 13+ requests notification permission after sign-in. FCM delivery and a Crashlytics debug crash were checked on a connected phone. `session_started`, `booking_status_changed` and `service_saved` appeared in Analytics DebugView on an API 26 emulator; a simulated API failure also appeared as a non-fatal Crashlytics report.

To test FCM, sign in on the Android phone while the mock server is running. The server keeps the most recently registered device token; an ADMIN can read it with `GET /__test/devices/latest`. In Firebase Console, open Messaging, create a notification campaign, choose Send test message, and paste that token. Put the app in the background before sending. A notification arriving on the phone confirms delivery; the mock server itself does not send FCM messages. To test the in-app list and booking tap, choose the Android app in Target, then add custom data `title`, `body` and `bookingId` in Additional options before sending a test message. These fields let the app save the message when the notification is opened.

The bell icon in the Android app opens a local Notifications list. Data messages handled by the app are saved there. A plain Firebase Console notification sent while the app is in the background is displayed by Android but does not appear in the local list because its title and body are not delivered to the app. Include custom data `title` and `body` to save it after a tap. A background Console notification uses the default new-bookings channel; a foreground message with `type=booking.cancelled` uses the cancelled-bookings channel. Include `bookingId` for booking navigation. The list is stored on the phone and cleared when the user signs out; it is not a server-side history.

For a signed AAB, create an ignored root `key.properties` with `storeFile`, `storePassword`, `keyAlias` and `keyPassword`, then run `./gradlew :app:bundleStagingRelease -PstagingBaseUrl=https://your-host/`. `storeFile` is relative to the repository root. Without credentials, the release bundle is unsigned. The default staging URL is a placeholder, so a release build needs a real hosted API before it can be used.


## How login works

1. The Compose login screen sends validated input to `AuthViewModel`.
2. `AuthRepository` calls `POST /auth/login` through Retrofit.
3. `SessionManager` saves the JWT through `TokenStore`, which encrypts it with Android Keystore AES-GCM.
4. OkHttp attaches the in-memory token to later requests. An HTTP 401 clears that same token and the UI returns to login.
5. On app restart, `SessionManager` loads the encrypted token and `GET /auth/me` validates it. A network error shows Retry without discarding the token.

The session is Android-owned. The cached Flutter engine receives the current token and URL over a method channel, and Flutter keeps the token in memory only. A 401 signs out both sides. Flutter uses Riverpod for providers and Dio for the service API.

To run only the Flutter catalogue on an iPhone, run `flutter run --dart-define=API_URL=https://YOUR_REACHABLE_API/` inside `flutter_catalogue`. The standalone login screen appears because the Android host is absent. A physical iPhone needs a server address reachable from the phone; the Kotlin dashboard, bookings and map remain Android-only.

## Bookings

The dashboard requests today's totals by status. Bookings can be searched by customer, filtered by status and date range, and browsed in pages of 10. Open a booking to see its details and status history. Swipe down to refresh either screen; the last successful sync time is shown. When offline, previously loaded bookings remain available and the UI marks them as saved data. Offline dashboard totals count the bookings currently cached on this device.

Allowed status changes are `PENDING → CONFIRMED/CANCELLED`, `CONFIRMED → IN_PROGRESS/CANCELLED`, and `IN_PROGRESS → COMPLETED`. Completed and cancelled bookings are final. The domain use case checks this before sending the versioned PATCH. Offline status changes are saved in Room, shown as pending, and retried by WorkManager when connected. A booking accepts one pending status change at a time. If the server reports a version conflict, the latest server booking replaces the pending change and the detail screen shows an issue for review. An authenticated WebSocket refreshes the list and dashboard after booking updates; it reconnects after a dropped connection.

The sync path is intentionally short: [CachedBookingRepository](app/src/main/java/com/serveeasy/ops/features/bookings/data/CachedBookingRepository.kt) saves API results through [BookingStore](app/src/main/java/com/serveeasy/ops/features/bookings/data/BookingStore.kt); the screens read the stored result. If a status PATCH cannot reach the server, the store records the requested status and [BookingSyncWorker](app/src/main/java/com/serveeasy/ops/features/bookings/data/BookingSyncWorker.kt) retries it. [BookingLiveUpdates](app/src/main/java/com/serveeasy/ops/features/bookings/data/BookingLiveUpdates.kt) saves newer WebSocket events through the same store. The store ignores events with an older version.

## Mock API

The server implements login and `GET /auth/me`; booking list, detail and status updates; location and device registration; service list, detail, create, edit and activation; and `/ws/admin/bookings`. The first eight seeded bookings are intentionally different scenarios: pending, confirmed, in progress, completed, cancelled, a second pending booking, a tomorrow booking, and a second in-progress booking. Booking list responses use pages of 10. ADMIN and STAFF may log in. Service writes require ADMIN; location posts require STAFF. For a local location-sharing check, an ADMIN can read the most recent staff post with `GET /__test/locations/latest`; it returns 404 until a fresh phone location is received.

Send `X-Mock-Failure: 500` to force HTTP 500 or `X-Mock-Failure: network` to close the connection. Send `X-Mock-Failure: conflict` on a booking status PATCH for HTTP 409 with the authoritative booking. A mismatched `expectedVersion` also causes 409. Authenticated `POST /__test/reset` restores seed data; `POST /__test/events` with `{"type":"booking.updated","bookingId":"booking-1"}` sends a WebSocket event. ADMIN can `POST /__test/bookings` with `customerName`, `serviceName` and `date` to create a booking and broadcast `booking.created`; a cancellation broadcasts `booking.cancelled`. The Node tests demonstrate these controls.

# ServeEasyOps
