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
  - 🚫 **Black list**: these numbers are always rejected;
  - ✅ **White list**: these numbers always get through, even if their country is blocked (e.g. a friend living abroad).
  - Each list can be switched on and off.
  - You can add one or more numbers by picking them from your **recent incoming calls** (the "Call logs" permission is requested only if you use this feature).
  - Any format is accepted: `333 1234567`, `+39 333 1234567`, `0044 20 7946 0000`…
  - A number ending in `*` blocks a **whole prefix** (e.g. `0899*`, `+44*`).
- **White-list-only mode.** Only numbers on your white lists (and, optionally, your saved contacts) can ring; every other call is rejected.
- **Hidden numbers.** Optionally reject calls from private numbers.
- **Log.** A list of blocked calls with the reason. Tap an entry to add that number to a list.
- **Status bar icon.** A 🛡️ shield at the top of the screen shows that protection is active and how many calls were blocked today.
- **Privacy.** No Internet access, no account: all data stays on the phone.

<p align="center">
<img src="docs/screenshot-onboarding.png" width="260" alt="Choosing countries on first launch">
&nbsp;&nbsp;
<img src="docs/screenshot-home.png" width="260" alt="Main screen">
&nbsp;&nbsp;
<img src="docs/screenshot-new-list.png" width="260" alt="Choosing the list type">
</p>

## Add the repository to F-Droid

<p align="center">
<a href="https://giovannidad.github.io/SpamCallBlocker/fdroid/repo?fingerprint=0FCCB8F64F834EB1B529A580C0DE75A404F6D453D8F4883BAABCC539BE8F9D77"><img src="docs/fdroid-qr.png" width="240" alt="QR code to add the SpamCallBlocker repository to F-Droid"></a>
</p>

With [F-Droid](https://f-droid.org) installed, scan the code with your camera, or tap the image on your phone. Alternatively: F-Droid → Settings → Repositories → **+** and paste:

```
https://giovannidad.github.io/SpamCallBlocker/fdroid/repo?fingerprint=0FCCB8F64F834EB1B529A580C0DE75A404F6D453D8F4883BAABCC539BE8F9D77
```

Then refresh and search for **SpamCallBlocker**: updates will arrive through F-Droid. Repository key fingerprint:
`0F CC B8 F6 4F 83 4E B1 B5 29 A5 80 C0 DE 75 A4 04 F6 D4 53 D8 F4 88 3B AA BC C5 39 BE 8F 9D 77`

## Requirements

- Android **10 (API 29)** or later.

## Installation

1. Download the APK from the [Releases](https://github.com/giovannidad/SpamCallBlocker/releases) page.
2. Open it on your phone and allow installs from "unknown sources" if asked.
3. Launch the app and choose the countries you want to receive calls from.
4. When asked, set the app as the default **"Caller ID & spam app"** (call screening) and allow notifications (needed for the status bar shield).

> **Upgrading from 1.0:** version 1.0 was signed with a debug key; from 1.1 the app uses a release key. Android will not install 1.1 over 1.0, so uninstall 1.0 first (settings and lists will need to be re-entered). From 1.1 onwards, updates install normally.

## How a call is evaluated

Rules are applied in this order:

| # | Rule | Result |
|---|------|--------|
| 1 | Master switch off | allowed |
| 2 | Number in an active **white list** | allowed |
| 3 | **White-list-only mode** on | only saved contacts get through (if that option is on), everything else is rejected |
| 4 | Number in an active **black list** | rejected |
| 5 | Hidden number (if the option is on) | rejected |
| 6 | Prefix of an **allowed country** | allowed |
| 7 | Any other country | rejected (or only the selected countries, in the other mode) |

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

### Signed release build

1. Create a key (once) and keep it safe together with its password: without the same key you can no longer publish updates.
   ```bash
   keytool -genkeypair -storetype PKCS12 -keystore spamcallblocker-release.jks -alias spamcallblocker -keyalg RSA -keysize 4096 -validity 10000
   ```
2. Copy `keystore.properties.example` to `keystore.properties` and fill in the values (the file is ignored by git). Alternatively, use the environment variables `SPAMBLOCKER_STORE_FILE`, `SPAMBLOCKER_STORE_PASSWORD`, `SPAMBLOCKER_KEY_ALIAS`, `SPAMBLOCKER_KEY_PASSWORD`.
3. Build:
   ```bash
   ./gradlew assembleRelease
   ```
   The signed, optimized APK is at `app/build/outputs/apk/release/app-release.apk`.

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
| `keystore.properties.example` | Template for the signing configuration |

## Tech stack

Kotlin · Jetpack Compose · Material 3 · Android `CallScreeningService` + `RoleManager` · libphonenumber

## License

[GNU General Public License v3.0](LICENSE)
