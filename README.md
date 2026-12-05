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

## Binary files (add these yourself)
These were not pushed because they are binary:
- `app/src/main/res/font/` : `fredoka_medium.ttf`, `fredoka_semibold.ttf`, `nunito_semibold.ttf`, `nunito_bold.ttf`, `nunito_extrabold.ttf`
- `gradle/wrapper/gradle-wrapper.jar`

Also run `chmod +x gradlew` after cloning.

## In-app update
The app reads `https://api.github.com/repos/IGIxPiKaChu/Cozy-Chat/releases/latest` (see `UpdateConfig` in `Updater.kt`).
To ship an update: raise `versionName`, build a signed APK, publish a GitHub release tagged `v1.1.0` with the `.apk` attached and the changes as bullet lines in the description.
The repo (or the repo holding the releases) must be public.
