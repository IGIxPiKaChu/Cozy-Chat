# Cozy Chat – Android (Jetpack Compose)

Native rebuild of `Cozy_Chat.html` (same screens, same look, same features).

| HTML page | Kotlin file |
|---|---|
| auth (splash, login, forgot/verify/new password, register, username, profile, done) | `AuthScreens.kt` |
| chats | `ChatsScreen.kt` |
| chat + contact profile | `ChatScreen.kt`, `ContactProfile.kt` |
| calls (+ call screen) | `CallsScreen.kt`, `Overlays.kt` |
| discover | `DiscoverScreen.kt` |
| profile | `ProfileScreen.kt` |
| settings (15 pages, nav/popup style pickers, live previews) | `SettingsScreen.kt` |
| in-app update (Help & about) | `Updater.kt`, `UpdateUi.kt` |

Shared: `Theme.kt` (clay shadows, palettes), `Widgets.kt`, `Overlays.kt` (sheets, popups, confetti),
`NavBar.kt` (15 styles), `IconSvg.kt` (icon set from the HTML), `State.kt` (settings store + app state), `Data.kt` (seed data).

Like the HTML prototype, data is local/simulated (no backend). Settings, profile and login are saved on device.

## In-app updates

The Help & about page checks the public `IGIxPiKaChu/Cozy-Chat` GitHub Releases feed. To publish an update, increase both `versionCode` and `versionName` in `app/build.gradle.kts`, build a release APK signed with the same app-signing key as the installed app, and attach it to a GitHub Release whose tag matches the version (for example, `v1.1.0`). The updater verifies the package, version, and signing certificate before offering Android's package installer.

## Build debug APK

Use JDK 17 and Android SDK platform 35, then run `./gradlew --no-daemon assembleDebug`. The APK is written to `app/build/outputs/apk/debug/`.

