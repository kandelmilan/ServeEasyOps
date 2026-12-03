# Architecture

ServeEasy Ops has one Android app module and an embedded Flutter module. Kotlin owns sign-in, bookings, the map, location sharing, notifications, and navigation. Flutter owns the service catalogue. Both use the same configurable API URL, so the mock and staging variants can point at different servers. Each native feature keeps its data, domain, and presentation code together; the domain layer contains the booking transition rules and repository contracts.

The booking screen reads Room through the repository. A REST refresh saves results to Room before updating the screen, and WebSocket messages save newer booking versions through the same path. This makes Room the source of truth for the list and detail screens. If a status change cannot reach the server, the repository saves a pending change locally and WorkManager retries it when the network returns. A server version conflict restores the authoritative booking and shows a sync issue for the user to review. The allowed status changes are checked in the domain layer, including when a button is visible.

The Android host stores the JWT with an Android Keystore key. An OkHttp interceptor attaches it to requests and signs out after a 401. A foreground service sends the staff device's location for an active booking at roughly one-minute intervals, then stops when sharing is cancelled or the booking ends. Firebase Messaging routes booking alerts to notification channels; Crashlytics records failed API calls and Analytics records key actions.

The catalogue uses Riverpod for state and Dio for requests. A cached Flutter engine avoids starting Dart each time the Services tab opens. A MethodChannel gives Flutter the current in-memory token and URL and tells Kotlin when a service changes. An EventChannel sends connectivity and pending-booking count to Flutter. Flutter does not persist the token.

The local [mock API](../mock_server/server.js) is an in-memory assessment fixture with demo accounts. It supports the required REST endpoints, WebSocket events, and error simulations. It is intended for local demonstrations; it is not a production backend.
