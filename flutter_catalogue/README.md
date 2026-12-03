# Flutter service catalogue

This Flutter module is embedded in the Android host. Riverpod manages the in-memory session and service providers; Dio calls the same API as the Kotlin app. The Android host supplies the token, base URL and role over `serveeasy/catalogue`. Flutter does not persist the token.

The service feature lives in `lib/features/services/`: domain types and repository contract, data model/API/repository, and presentation screens/providers. ADMIN can add, edit and activate services. STAFF can browse them. The backend enforces the same role rule.

For Flutter-only development, run `flutter run --dart-define=API_URL=http://10.0.2.2:3000/` on an Android emulator. On a physical device, use an API address reachable from the device. The standalone login screen is shown when there is no Android host; use the mock server's demo account. iOS may require HTTPS or a local App Transport Security exception for a development HTTP server.

Run `flutter analyze` and `flutter test` after changes. The root [README](../README.md) explains how to build the complete Android app.
