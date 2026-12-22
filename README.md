# Rokid Tesla HUD (Android)

[![Buy Me a Coffee](https://cdn.buymeacoffee.com/buttons/v2/default-yellow.png)](https://buymeacoffee.com/goofoo)

Android app that connects to the **Tesla Fleet API** and streams live vehicle data to **Rokid AR glasses** (TCP :8092).

```
Tesla Fleet API ──HTTPS──▶ Android (RokidTesla) ──TCP :8092──▶ Rokid Glasses
```

The Android app is a full port of the iOS companion (`rokid-tesla-ios`), built with Kotlin + Jetpack Compose.

## What's displayed

### On the Rokid glasses (TCP :8092)

```json
{"type":"vehicle","vehicle":"Model Y","text":"89%  268 mi  Disconnected  |  🔒 Locked"}
{"type":"vehicle","vehicle":"Model Y","text":"42%  126 mi  ⚡ 28 mi/hr  11 kW"}
{"type":"alert","text":"✅ Model Y fully charged!"}
{"type":"alert","text":"🪫 Low battery: 17%  51 mi"}
```

### In the app

| Tab | Content |
|-----|---------|
| **Dashboard** | Battery bar, charging ETA, climate temps, lock/drive state, command chips |
| **Glasses** | Live format preview on HUD mockup, raw JSON, client count |
| **Settings** | Token entry, region picker, poll interval, alerts |

## Display formats

| Format | Example |
|--------|---------|
| **Compact** | `89%  268 mi  Disconnected  \|  🔒 Locked` |
| **Detailed** | Multi-line: name, battery, charge rate, climate, odometer |
| **Minimal** | `89%  268 mi` |

## Commands

| Button | Action |
|--------|--------|
| Lock / Unlock | Toggle door locks |
| Start / Stop Climate | HVAC on/off |
| Honk | Horn |
| Flash | Flash headlights |
| Charge Port | Open charge port door |

## Alerts (pushed to glasses immediately)

| Alert | Condition |
|-------|-----------|
| ✅ Charge Complete | `charging_state` Charging → Complete |
| 🪫 Low Battery | Battery ≤ threshold % while unplugged |
| 🔓 Left Unlocked | Transitions Unlocked while Parked |

## Tech stack

| Layer | Library |
|-------|---------|
| UI | Jetpack Compose + Material 3 |
| Navigation | Navigation Compose |
| ViewModel | Lifecycle ViewModel + StateFlow |
| HTTP | OkHttp 4 |
| JSON | Gson |
| Settings | DataStore Preferences |
| TCP server | Java `ServerSocket` in coroutine |
| Async | Kotlin Coroutines |

## Setup

1. Open the project in **Android Studio Hedgehog** (or newer).
2. Build and run on a phone running **Android 8.0+ (API 26+)**.
3. In **Settings**:
   - Paste your Tesla Fleet API access token.
   - Optionally add a refresh token for auto-renewal.
   - Choose your region (North America / Europe / China).
   - Tap **Apply & Reload**.
4. If the vehicle is asleep, tap **Wake** on the Dashboard.
5. Connect Rokid glasses to the same Wi-Fi; point TCP client at `<phone-ip>:8092`.

## Getting a Tesla token

1. Visit [auth.tesla.com](https://auth.tesla.com) or use the [Fleet API OAuth flow](https://developer.tesla.com/docs/fleet-api/authentication/overview).
2. For quick testing, tools like [tesla-info.com/tesla-token.php](https://tesla-info.com/tesla-token.php) can generate tokens.
3. Paste the `access_token` (and optionally `refresh_token`) into Settings.

## Building

```bash
# Clone and open in Android Studio, or build from CLI:
./gradlew assembleDebug
```

> **Note**: The Gradle wrapper JAR is not included. Run `gradle wrapper` once to generate it,  
> or open the project in Android Studio which will bootstrap it automatically.

## Tesla Fleet API endpoints used

| Method | Endpoint |
|--------|----------|
| GET | `/api/1/vehicles` |
| POST | `/api/1/vehicles/{id}/wake_up` |
| GET | `/api/1/vehicles/{id}/vehicle_data?endpoints=charge_state,climate_state,drive_state,vehicle_state` |
| POST | `/api/1/vehicles/{id}/command/door_lock` |
| POST | `/api/1/vehicles/{id}/command/door_unlock` |
| POST | `/api/1/vehicles/{id}/command/auto_conditioning_start` |
| POST | `/api/1/vehicles/{id}/command/auto_conditioning_stop` |
| POST | `/api/1/vehicles/{id}/command/honk_horn` |
| POST | `/api/1/vehicles/{id}/command/flash_lights` |
| POST | `/api/1/vehicles/{id}/command/charge_port_door_open` |

## Requirements

- Android 8.0+ (API 26)
- Android Studio Hedgehog+
- Tesla account with Fleet API access
- Rokid AR glasses on the same Wi-Fi (optional — app works standalone)
