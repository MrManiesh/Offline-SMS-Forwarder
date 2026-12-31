<div align="center">

<img src="assets/logo.png" width="116" alt="Offline SMS Forwarder Logo" />

<h1>Offline SMS Forwarder</h1>

<p><em>Air-gapped, SMS-only message forwarding with clean Light &amp; Dark themes</em></p>

<p>
  <img src="https://img.shields.io/badge/ANDROID-7.0%2B-EE3C26?style=for-the-badge&labelColor=111318" alt="Android 7.0+" />
  <img src="https://img.shields.io/badge/PURE%20JAVA-NO%20EXTERNAL%20DEPS-EE3C26?style=for-the-badge&labelColor=111318" alt="Pure Java" />
  <img src="https://img.shields.io/badge/APK-~984%20KB-EE3C26?style=for-the-badge&labelColor=111318" alt="APK ~984 KB" />
</p>
<p>
  <img src="https://img.shields.io/badge/RELAY-SMS%20%26%20GMAIL%20SMTP-EE3C26?style=for-the-badge&labelColor=111318" alt="SMS and Gmail SMTP" />
  <a href="https://github.com/MrManiesh/Offline-SMS-Forwarder/releases/tag/v3.2">
    <img src="https://img.shields.io/badge/LATEST%20RELEASE-V3.2-EE3C26?style=for-the-badge&labelColor=111318" alt="Latest Release v3.2" />
  </a>
</p>

<p>
  <a href="https://rookieenough.github.io/Orion-Data/app/?id=offline-sms-forwarder">
    <img src="https://raw.githubusercontent.com/RookieEnough/Orion-Store/main/assets/orion-badge.png" height="54" alt="Get it on Orion Store" />
  </a>
</p>

</div>

---

**Offline SMS Forwarder** (`com.mrmaniesh.smsforward`) is a lightweight Android utility written in **pure Java** using standard Android Framework APIs (`Activity`, `Service`, `BroadcastReceiver`, `SmsManager`, `SSLSocket`, `SharedPreferences`) with zero third-party SDKs. Incoming SMS messages can be forwarded over cellular SMS (works completely offline), via Gmail SMTP (`Sender Gmail ID`, `App Password`, and required `Forward to email`), or both together when online—choose whichever mode(s) you want. Styled with a high-contrast Red, White, and Charcoal **Light** (`#FFFFFF` / `#F4F5F7` / `#EE3C26`) and **Dark** (`#14161B` / `#0B0C0F` / `#EE3C26`) theme, it adapts to your device or switches live from the header. Note: SMS forwarding uses your SIM's SMS service and may incur carrier charges based on your mobile plan, while Email forwarding requires an active internet connection.

---

## Screenshots

<table>
  <tr>
    <td align="center">
      <strong>Setup &amp; Permissions (Dark)</strong><br />
      <img src="assets/screenshots/01-dark-setup.jpg" width="230" alt="Offline SMS Forwarder Setup Dark Mode" />
    </td>
    <td align="center">
      <strong>Active Service (Dark)</strong><br />
      <img src="assets/screenshots/02-dark-active.jpg" width="230" alt="Offline SMS Forwarder Active Dark Mode" />
    </td>
    <td align="center">
      <strong>Active Service (Light)</strong><br />
      <img src="assets/screenshots/03-light-active.jpg" width="230" alt="Offline SMS Forwarder Active Light Mode" />
    </td>
  </tr>
</table>

---

## Use Cases

| Scenario | How Offline SMS Forwarder Helps |
| :--- | :--- |
| **Carrying Two Phones** | Keep a secondary SIM phone plugged in at home or on your desk and automatically receive all of its incoming messages on your primary phone. |
| **OTP & Bank Alerts** | Receive banking notifications, login codes, and 2FA OTP SMS from a spare device directly on your main phone—without needing mobile data or Wi-Fi. |
| **Travel & SIM Swaps** | Leave your home-country SIM active in a spare Android phone while traveling with a local SIM so you never miss verification texts. |
| **Work & On-Call Phones** | Route incoming SMS from a shared support, delivery, or business phone to whichever teammate's phone is currently on duty. |
| **Zero-Internet / Low-Data Areas** | Works on SIM plans without active data or in weak-internet zones where only basic cellular SMS signal is available. |
| **Family & Caregiver Alerts** | Mirror important appointment, pharmacy, or utility SMS from a family member's phone to a caregiver's device automatically. |

---

## Architecture & Components

| Component | Trigger / API | Responsibility |
| :--- | :--- | :--- |
| **`SmsForwarderService`** | `startForegroundService` / `START_STICKY` | Maintains a persistent, non-dismissible notification (`specialUse` FGS type on Android 14+) so the process stays alive in the background |
| **`SmsReceiver`** | `android.provider.Telephony.SMS_RECEIVED` | Extracts incoming PDUs via `Telephony.Sms.Intents.getMessagesFromIntent()`, merges multipart bodies per sender, and triggers SMS and/or Email forwarding |
| **`SmsForwarder`** | `SmsManager` (`divideMessage` + send) | Formats `"From: <sender>\n<body>"` and sends single or multipart SMS directly to the saved target phone number |
| **`EmailForwarder`** | `SSLSocket` (`smtp.gmail.com:465`) | Sends UTF-8 emails asynchronously over TLS using your Gmail ID and 16-character App Password (with built-in test email support) |
| **`SmsSendStatusReceiver`** | Explicit immutable `PendingIntent` | Receives carrier send results (`Activity.RESULT_OK` or `SmsManager.RESULT_ERROR_*`) and appends them to the local activity log |
| **`BootReceiver`** | `BOOT_COMPLETED` / `QUICKBOOT_POWERON` / `MY_PACKAGE_REPLACED` | Automatically restarts `SmsForwarderService` after reboot or app upgrade when forwarding is enabled and required SMS permissions are granted |
| **`MainActivity`** | Launcher `Activity` | Manages SMS & Gmail channel toggles, target inputs, test email, runtime permission prompts, live theme switching, and local activity logs |
| **`AboutActivity`** | Secondary `Activity` | Displays app identity, offline permission guarantee, and common SMS forwarding use cases |

---

## Highlights

- **Dual Relay (SMS & Gmail Email)**: Forward incoming SMS offline via cellular SIM (`SmsManager`), via Gmail SMTP (`smtp.gmail.com:465`), or both at once—with zero third-party SDKs or telemetry.
- **Multipart SMS Preservation**: Incoming long messages arriving across multiple PDUs are reconstructed per sender before forwarding, and long outgoing payloads are cleanly divided via `SmsManager.divideMessage()`.
- **Persistent Foreground Service**: Uses a low-importance `NotificationChannel` with `setOngoing(true)` and `FOREGROUND_SERVICE_SPECIAL_USE` compliance for Android 14+.
- **Boot Auto-Restart**: Resumes background readiness automatically after device restarts without manual intervention.
- **Light, Dark & Auto Themes**: Built-in header toggle cycles between **Auto** (follows system), **Light**, and **Dark** themes.
- **Runtime Permission Flow**: Requests `RECEIVE_SMS`, `SEND_SMS`, and `POST_NOTIFICATIONS` (Android 13+) cleanly with a direct shortcut to **App Settings**.

---

## Declared Permissions

| Permission | Purpose |
| :--- | :--- |
| `RECEIVE_SMS` | Listen for incoming `SMS_RECEIVED` broadcasts |
| `SEND_SMS` | Forward incoming SMS text via `SmsManager` |
| `INTERNET` | Connect to `smtp.gmail.com:465` over TLS when Email forwarding is enabled |
| `ACCESS_NETWORK_STATE` | Check active internet connectivity before sending Gmail SMTP requests |
| `RECEIVE_BOOT_COMPLETED` | Restart `SmsForwarderService` automatically on device boot |
| `FOREGROUND_SERVICE` | Run the persistent background listener service |
| `FOREGROUND_SERVICE_SPECIAL_USE` | Required foreground service type declaration on Android 14+ (`targetSdkVersion 34`) |
| `POST_NOTIFICATIONS` | Display the persistent foreground notification on Android 13+ |

## How to Allow SMS Permissions (Android 13+)

When sideloading the APK outside Google Play, Android blocks `RECEIVE_SMS` and `SEND_SMS` as **Restricted settings** (`"App was denied access to SMS"`). Enable them in 4 quick steps (also accessible anytime inside the app via **How to Give Permission?**):

1. Open **Offline SMS Forwarder** and tap **Settings** inside the **Permissions** card to jump straight to **App info**.
2. In **App info**, tap the **`⋮`** (three dots) menu in the top-right corner.
3. Tap **Allow restricted settings** (and confirm with your device PIN/biometrics if prompted).
4. Return to **Offline SMS Forwarder** and tap **Grant Required Permissions** to allow `RECEIVE_SMS` and `SEND_SMS`.

<p align="center">
  <img src="assets/screenshots/permission-guide.jpg" width="320" alt="How to Allow SMS Permissions Guide" />
</p>

## How to Get a Gmail App Password

To forward SMS to an email inbox via Gmail, Google requires **2-Step Verification** and a **16-character App Password** (your regular Gmail login password will not work). You can also view this guide anytime inside the app via **How to Get Gmail App Password?**:

1. Open [myaccount.google.com](https://myaccount.google.com) and go to **Security**.
2. Turn **2-Step Verification** **ON** if it is not already enabled.
3. Search for **App passwords** in your Google Account settings (or open [myaccount.google.com/apppasswords](https://myaccount.google.com/apppasswords)).
4. Enter a label (such as `SMS Forwarder`), click **Create**, and paste the generated 16-character App Password into the app.

<p align="center">
  <img src="assets/screenshots/gmail-app-password-guide.jpg" width="320" alt="How to Get a Gmail App Password Guide" />
</p>

---

## Download & Build

Download the signed **Release** (`Offline-SMS-Forwarder-release.apk`) or **Debug** (`Offline-SMS-Forwarder-debug.apk`) APK directly from [**GitHub Releases**](https://github.com/MrManiesh/Offline-SMS-Forwarder/releases/latest).

To compile, 4-byte align, sign, and verify from the CLI (requires `aapt2`, `javac` JDK 8+, `d8`, `apksigner`, `keytool`, `python3`, `zip`, and Android SDK platform `android-34`):

```bash
./build.sh          # builds both release & debug APKs
./build.sh release  # builds Offline-SMS-Forwarder-release.apk only
./build.sh debug    # builds Offline-SMS-Forwarder-debug.apk only
```

This outputs `Offline-SMS-Forwarder-release.apk` and `Offline-SMS-Forwarder-debug.apk` in the project root and verifies signatures with `apksigner verify --verbose`. Standard Gradle files (`settings.gradle`, `build.gradle`, `app/build.gradle`) are also included for Android Studio.

---

## Changelog

### v3.2
- **Updated Message Template (Optional Device Name, Date & Time, SIM Info)**: Include your **Device Name** (`{device}`), **Date & Time** (`{datetime}`, `{date}`, `{time}`), **SIM & SubId** (`{sim}`, `{subid}`), and **OTP** (`{otp}`) in forwarded messages. Every item is optional, can be toggled on/off, and can be moved up or down (`↑` / `↓`) in **Setup → Rules → Custom Message Format** (or picked via the new **Full Info** preset).
  - **Device Name (`{device}`)**: Custom name for your phone (e.g., `Office Phone`) so you know which device received the message; defaults to your phone model if left empty.
  - **Date & Time (`{datetime}`, `{date}`, `{time}`)**: Shows when the message was forwarded (e.g., `2026-12-31 22:35:00`).
  - **SIM & SubId (`{sim}`, `{subid}`)**: Shows which SIM card and SIM subscription ID received the SMS on dual-SIM phones.
  - **Demo Template (`Full Info`):**
    ```text
    From: {sender}
    {body}

    {sim} (SubId: {subid})
    {datetime}
    {device}
    ```
  - **Example Forwarded Message:**
    ```text
    From: HDFCBK
    Your OTP is 482910 for Rs. 500

    SIM 1 (SubId: 8)
    2026-12-31 22:35:00
    Office Phone
    ```
- **Easier Multiple Phone Numbers & Recipient Emails**: Replaced comma-separated entry with a simple **input box + Add button** in **Setup → SMS** and **Setup → Email**. Added numbers and emails appear in a list above the box where you can **Edit** or **Remove (`✕`)** any entry with one tap.

### v3.1
- **Battery Optimization Check (`Setup → Perms`)**: Checks `PowerManager.isIgnoringBatteryOptimizations()`, displays **Unrestricted / Optimized** status, and adds a **Battery Settings** shortcut (`ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`).
- **Pending Email Retry Queue**: Failed/offline emails are saved locally and automatically retried when internet reconnects (`ConnectivityManager.NetworkCallback` in `SmsForwarderService`), with a manual **Retry** action on `Home` and `Setup → Email`.
- **Gmail App Password Show/Hide Toggle**: Added a **Show / Hide** button on the App Password input in `Setup → Email`.
- **Live Stats Bar on Home**: Displays live **Forwarded** and **Filtered** counts right below the status card on `Home`.

### v3.0
- **Smart Filtering & OTP/Banking Mode**: Filter incoming SMS by **All SMS**, **OTP & Banking Only**, or **Custom Keywords**, plus block-words (`Exclude`), sender **Whitelist / Blacklist**, and automatic `[OTP: <code>]` header/subject highlighting.
- **Dual-SIM Support**: Filter incoming SMS by **Both SIMs**, **SIM 1 Only**, or **SIM 2 Only**, choose the outgoing SIM (**System Default**, **Same as Incoming**, **SIM 1**, or **SIM 2**), and tag `{sim}` in forwarded messages.
- **Multiple Targets & Smart Channel Routing**: Forward to multiple comma-separated phone numbers and email addresses, with routing modes such as `OTP/Bank → SMS + Email, Others → Email Only`.
- **Custom Message Format & Send Test SMS**: Customize templates with `{sender}`, `{body}`, `{sim}`, `{time}`, and `{otp}` placeholders (with quick presets and live preview), plus a **Send Test** button in `Setup → SMS`.

### v2.0
- **Redesigned 3-Tab Floating Pill UI**: Replaced the single long scrolling screen with clean **Home**, **Setup** (`SMS` · `Email` · `Permissions` segmented tabs), and **Activity** views using the Red, White, and Charcoal Light & Dark palettes.
- **Gmail Email Forwarding**: Forward incoming SMS via Gmail SMTP (`smtp.gmail.com:465`) using your Sender Gmail ID, 16-character App Password, and required Forward To email address, plus a **Send Test** verifier.
- **Independent Channel Toggles**: Choose SMS-only (works offline), Email-only (requires internet), or both running together when online.
- **Internet & Relay Mode Notice**: Added clear in-app banners explaining offline SMS behavior vs. active-internet requirement for Email forwarding.
- **Gmail App Password Guide**: Added an in-app visual 4-step guide (`How to Get Gmail App Password?`) and direct Google Security shortcut.
- **Consistent In-Place Updates**: Updated `build.sh` to reuse a persistent signing keystore outside `build/` so future APK updates install cleanly without uninstalling.

### v1.5
- **New Red, White & Black Theme**: Updated Light (`#FFFFFF` / `#F4F5F7` / `#EE3C26`) and Dark (`#14161B` / `#0B0C0F` / `#EE3C26`) color system inspired by Delhivery Direct.
- **Updated App Logo**: Applied the Red Bubble + Black Wings on White Bubble-to-Plane Glide icon across adaptive/legacy launcher mipmaps and GitHub assets.
- **Carrier SMS Charge Warning**: Added a visible warning banner on both the main screen and About screen noting that standard/international carrier SMS rates may apply.

### v1.0
- **100% Offline SMS Forwarding**: Forward incoming SMS messages (`SMS_RECEIVED`) using `SmsManager` without declaring `INTERNET`.
- **Foreground Service & Boot Auto-Restart**: Persistent notification (`SmsForwarderService`) and `BootReceiver` auto-start after reboot.
- **Multipart & Delivery Logging**: Reconstructs multipart incoming PDUs, divides long outgoing SMS, and logs carrier send status locally.
- **In-App Guides & Themes**: Added About & Use Cases screen, Android 13+ restricted-settings visual permission guide dialog, and live Auto/Light/Dark theme toggle.

---

## Project Structure

- `app/src/main/AndroidManifest.xml` — App manifest, permissions, foreground service declaration, and receivers (`com.mrmaniesh.smsforward`, `v3.2`)
- `app/src/main/java/com/mrmaniesh/smsforward/`
  - `MainActivity.java` — 3-tab floating pill UI (`Home`, `Setup`, `Activity`), segmented setup views, theme switcher, and guide dialogs
  - `AboutActivity.java` — App info and common SMS forwarding use cases screen
  - `ThemeHelper.java` — Shared Light/Dark/System theme applicator
  - `SmsForwarderService.java` — Foreground service and persistent notification builder
  - `SmsReceiver.java` — Incoming `SMS_RECEIVED` broadcast receiver
  - `SmsForwarder.java` — `SmsManager` multi-target & Dual-SIM SMS sender + `sendTestSms`
  - `EmailForwarder.java` — Pure-Java Gmail SMTP-over-SSL multi-recipient forwarder and test email helper
  - `MessageRules.java` — Filtering (`All`, `OTP & Bank`, `Keywords`, whitelist/blacklist), OTP extraction, routing, and template formatting
  - `SimHelper.java` — Dual-SIM slot/carrier detection and per-SIM `SmsManager` selection
  - `SmsSendStatusReceiver.java` — Carrier send-status logger
  - `BootReceiver.java` — Boot and package-replace auto-restart receiver
  - `PermissionHelper.java` — Cross-API permission checks
  - `PrefsHelper.java` — Local `SharedPreferences` config, theme mode, and activity log store
- `app/src/main/res/` — Light & Dark theme attributes/styles, frosted card & warning/pill drawables, Red/White/Black Bubble-to-Plane Glide icon, guide dialogs, and guide images (`img_permission_guide.jpg`, `img_gmail_guide.jpg`)
- `assets/` — Brand logo (`logo.png`) and `screenshots/` directory
- `build.sh`, `tools/zipalign.py`, `tools/render_icons.py` — CLI build, 4-byte APK alignment, and icon generation scripts

---

## 🤝 How Offline SMS Forwarder Was Built

**Offline SMS Forwarder** was built by a human + AI tag team:

- **Manish Choudhary (`@MrManiesh`) — Vision & Product Lead**  
  Defined the offline SMS-only architecture, chose the name and Bubble-to-Plane Glide logo, directed the Light/Dark color system, and drove the `v1.0` release.
- **Antigravity — Pure-Java Implementation & Build Pipeline**  
  Wrote the Android Java components, adaptive themes, CLI APK build & 4-byte alignment pipeline, and packaged the `v1.0` GitHub release.

---

<div align="center">

Made with ❤️ by **Manish Choudhary** · [github.com/MrManiesh](https://github.com/MrManiesh)

</div>
