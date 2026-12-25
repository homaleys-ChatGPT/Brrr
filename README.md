# SPECTRAL

Read-only Android Bitcoin and Ethereum dashboard. The dashboard displays block heights; network clients also expose address and transaction lookups. No private keys or transaction signing.

Build: JDK 17, Android SDK 35, Gradle 8.9. Run `gradle :app:assembleDebug` from the project root. Alternatively push to GitHub and run Actions → Build debug APK. Download the `Spectral-debug` artifact from a successful run. APK path: `app/build/outputs/apk/debug/app-debug.apk`.

Build and device runtime have not been verified in this environment. Public endpoints may be unavailable or rate-limited.
Clients.kt 
