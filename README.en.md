<p align="center"><img src="docs/icon.png" width="120" alt="SpamCallBlocker icon"></p>

<h1 align="center">SpamCallBlocker</h1>

<p align="center">
Android app that automatically rejects calls from abroad and from numbers you choose.<br>
<a href="README.md">🇮🇹 Italiano</a> · 🇬🇧 English
</p>

---

> The app's interface is currently in Italian.

## Features

- **Country blocking.** On first launch you pick the countries you want to receive calls from (e.g. 🇮🇹 Italy). Calls from every other international prefix are **rejected automatically**: the phone does not ring and the caller hears a busy tone.
  - Alternatively, you can block **only the countries you select**.
- **Custom lists.** Create as many lists as you like and add numbers by hand, even if they are not in your contacts:
  - 🚫 **Blocked**: these numbers are always rejected;
  - ✅ **Allowed**: these numbers always get through, even if their country is blocked (e.g. a friend living abroad).
  - Each list can be switched on and off.
  - Any format is accepted: `333 1234567`, `+39 333 1234567`, `0044 20 7946 0000`…
  - A number ending in `*` blocks a **whole prefix** (e.g. `0899*`, `+44*`).
- **Hidden numbers.** Optionally reject calls from private numbers.
- **Log.** A list of blocked calls with the reason. Tap an entry to add that number to a list.
- **Status bar icon.** A 🛡️ shield at the top of the screen shows that protection is active and how many calls were blocked today.
- **Privacy.** No Internet access, no account: all data stays on the phone.

<p align="center">
<img src="docs/screenshot-onboarding.png" width="260" alt="Choosing countries on first launch">
&nbsp;&nbsp;
<img src="docs/screenshot-home.png" width="260" alt="Main screen">
</p>

## Requirements

- Android **10 (API 29)** or later.

## Installation

1. Download the APK from the [Releases](https://github.com/giovannidad/SpamCallBlocker/releases) page.
2. Open it on your phone and allow installs from "unknown sources" if asked.
3. Launch the app and choose the countries you want to receive calls from.
4. When asked, set the app as the default **"Caller ID & spam app"** (call screening) and allow notifications (needed for the status bar shield).

## How a call is evaluated

Rules are applied in this order:

| # | Rule | Result |
|---|------|--------|
| 1 | Master switch off | allowed |
| 2 | Number in an active **Allowed** list | allowed |
| 3 | Number in an active **Blocked** list | rejected |
| 4 | Hidden number (if the option is on) | rejected |
| 5 | Prefix of an **allowed country** | allowed |
| 6 | Any other country | rejected (or only the selected countries, in the other mode) |

Numbers without an international prefix are treated as belonging to your home country.

## Known limitations

- **Spoofed numbers.** A lot of foreign spam uses forged local numbers: they show your national prefix, so country blocking cannot catch them. Use lists or `*` prefixes for those.
- **Saved contacts.** On some phones Android does not send calls from saved contacts through the screening app.
- **Shared prefixes.** Matching is done on the international calling code: allowing Italy (+39) also allows San Marino and Vatican City; allowing the United States (+1) allows all of North America.
- On Android 14+ the user can dismiss the shield notification; it comes back the next time the app is opened or a call is blocked.

## Building from source

You need JDK 17+ and the Android SDK (compileSdk 37.2).

```bash
git clone https://github.com/giovannidad/SpamCallBlocker.git
cd SpamCallBlocker
./gradlew testDebugUnitTest assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

### Project layout

| Path | Contents |
|------|----------|
| `app/src/main/java/it/spamblocker/data/CallDecider.kt` | Decision logic (block / allow) |
| `app/src/main/java/it/spamblocker/data/PhoneNumbers.kt` | Number parsing with [libphonenumber](https://github.com/google/libphonenumber) |
| `app/src/main/java/it/spamblocker/data/Repository.kt` | Storage for settings, lists and log |
| `app/src/main/java/it/spamblocker/service/BlockerScreeningService.kt` | `CallScreeningService` that rejects calls |
| `app/src/main/java/it/spamblocker/service/StatusNotifier.kt` | Shield icon in the status bar |
| `app/src/main/java/it/spamblocker/ui/` | User interface (Jetpack Compose) |
| `app/src/test/` | Tests for the blocking logic |

## Tech stack

Kotlin · Jetpack Compose · Material 3 · Android `CallScreeningService` + `RoleManager` · libphonenumber
