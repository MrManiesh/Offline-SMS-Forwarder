<p align="center">
  <img src="assets/logo/logo-rounded.png" width="110" alt="Offline SMS Forwarder Logo" />
</p>

<h1 align="center">Offline SMS Forwarder</h1>

<p align="center">
  A lightweight Java Android application (<code>com.mrmaniesh.smsforward</code>) that forwards incoming SMS messages to another phone using only SMS, with zero internet permission or network calls.
</p>

## Features

- **100% Offline (SMS-Only)**: Does not declare `INTERNET` in `AndroidManifest.xml`; sends messages exclusively via Android's `SmsManager`.
- **Foreground Service**: Persistent, non-dismissible notification (`SmsForwarderService`) keeps the app active in the background (`FOREGROUND_SERVICE_SPECIAL_USE` on Android 14+).
- **Incoming SMS Broadcast Receiver**: `SmsReceiver` listens for `android.provider.Telephony.SMS_RECEIVED`, reconstructs multipart SMS PDUs per sender, and triggers forwarding.
- **Multipart SMS Forwarder**: `SmsForwarder` formats `"From: <sender>\n<body>"`, divides long messages with `SmsManager.divideMessage()`, and tracks delivery status locally via `SmsSendStatusReceiver`.
- **Device Boot Receiver**: `BootReceiver` automatically restarts `SmsForwarderService` on `BOOT_COMPLETED`, `QUICKBOOT_POWERON`, and `MY_PACKAGE_REPLACED` when forwarding is enabled and permissions are granted.
- **Runtime Permissions**: Handles `RECEIVE_SMS`, `SEND_SMS`, and `POST_NOTIFICATIONS` (Android 13+) directly from `MainActivity`.
- **Light & Dark Themes**: Supports System (`Auto`), `Light`, and `Dark` theme switching.

## Download

Download the pre-built APK (`Offline-SMS-Forwarder.apk`) from the [GitHub Releases](https://github.com/MrManiesh/Offline-SMS-Forwarder/releases) page.

> **Note for Android 13+ sideloaded installs**: If SMS permission toggles are disabled under "Restricted setting", open **App info → ⋮ → Allow restricted settings** before granting `RECEIVE_SMS` and `SEND_SMS`.

## Build From Source

Requires Java (`javac`), Android SDK platform `android-34`, `aapt2`, `d8`, `apksigner`, `keytool`, `zip`, and `python3`:

```bash
./build.sh
```

This builds, 4-byte aligns, signs, and verifies `Offline-SMS-Forwarder.apk` in the project root. You can also open the project in Android Studio using the included Gradle files (`settings.gradle`, `build.gradle`, `app/build.gradle`).

## External Assets

Brand logos (`PNG` and `SVG`) and the `screenshots/` directory are available in [`assets/`](assets/README.md).
