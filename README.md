# Refire

**You open a distracting app. Refire plays your own motivation and sends you back to work.**

An Android focus app. Pick the apps that distract you and start Focus. If you open one of them, you don't get a cold "blocked" message: you get a video, a picture or a voice recording you chose yourself.

<p>
<img src="magaza/gorseller/ekran-en-1.png" width="24%" alt="Block screen with the user's own motivation">
<img src="magaza/gorseller/ekran-en-2.png" width="24%" alt="Focus running, with time left and today's numbers">
<img src="magaza/gorseller/ekran-en-3.png" width="24%" alt="List of the user's motivations">
<img src="magaza/gorseller/ekran-en-5.png" width="24%" alt="Weekly report and fire levels">
</p>

## Features

- Focus for a set time, until a date, or until you stop it
- Breaks you earn by working, and a weekly plan that starts on its own
- Your own videos, pictures and voice recordings, taking turns
- Streaks, fire levels and a weekly report
- Friend Lock: ending early needs a code only your friend knows
- English and Turkish
- No internet permission, no account, no ads: everything stays on the phone

## How it works

```
EngelServisi (foreground service)
   │  asks UsageStatsManager which app is in front, every half second
   │  asks Odak: "is this app closed right now?"
   ▼
Curtain (overlay) ──► EngelActivity: motivation, wait, then decide
```

| Part | What it does |
|---|---|
| [`Odak.kt`](app/src/main/java/com/refire/app/Odak.kt) | All timing rules in one pure Kotlin class. The screen and the service both read it, so they can't disagree. |
| [`EngelServisi.kt`](app/src/main/java/com/refire/app/EngelServisi.kt) | Watches the app in front and opens the block screen. |
| [`Uygulama.kt`](app/src/main/java/com/refire/app/Uygulama.kt) | App state and navigation. Anything that loosens a rule during Focus goes through one lock. |
| [`Ates.kt`](app/src/main/java/com/refire/app/Ates.kt) | The fire, drawn live by a shader on Android 13+, with a simple version for older phones. |

### Problems solved along the way

- Some phones silently refuse to restart apps after a reboot. Refire compares Android's boot counter with its own to notice, and tells the user.
- Xiaomi only lets an app open a screen from the background if it already has a visible window, so a curtain is drawn first.
- Focus can last for months. Finding its end must not scan every minute in between.

The code is written in Turkish: `Odak` is focus, `Mola` is break, `Ates` is fire.

## Build

Kotlin, Jetpack Compose, Material 3. Android 8.0 (API 26) and up.

```
./gradlew :app:testDebugUnitTest :app:assembleDebug
```
