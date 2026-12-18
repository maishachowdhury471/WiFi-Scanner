# WiFi Scanner — v1.5.2

Native Android app (Java, AppCompat). WiFi scanning needs native APIs, so
this is not a web/PWA app. English by default, fully usable in Bangla
(বাংলা) from the header switch; light and dark mode from the header toggle.

- Package: `com.maisha.wifiscanner.app`, versionCode 14, versionName 1.5.2
- minSdk 24, targetSdk 35
- Live on APKPure: https://apkpure.com/p/com.maisha.wifiscanner.app

## Features
1. **Scan** — nearby WiFi (name, dBm, 2.4/5 GHz, channel, WPA2/WPA3/open), connected network marked.
2. **My WiFi** — live signal meter, link speed, IP, gateway, DNS, security check, data usage with top apps, WiFi settings and router page shortcuts.
3. **Channel** — crowding per channel, least-crowded channel advice (1/6/11 on 2.4 GHz).
4. **Speed** — ping + download/upload (speed.cloudflare.com), speed diary with chart and time-of-day averages.
5. **Devices** — devices on the same WiFi (ARP + ping sweep), live phone count, new-device alert, router and own phone marked.
6. **QR** — scan a WiFi QR to see its name/password and connect; create a QR for your own WiFi and save it as an image.
7. **Map** — measure signal room by room to build a home signal map.

## Build
```bash
bash build-apk.sh   # offline Gradle build, JDK 17 + Gradle 8.11.1 + Android SDK 35
```
Release signing uses a local keystore that is intentionally **not** in this
repository. Updates must be signed with the same keystore to install over
the published app.

## Limits (honest)
- On Android 13+ scanning uses the nearby-WiFi-devices permission (no
  location needed). On Android 12 and below, Android requires location
  on + location permission to list nearby WiFi.
- Android throttles repeated scans — previous results are shown then,
  and the app says so.
- It never reveals or hacks anyone's WiFi password; a QR only contains what
  its maker put in it.
- Phone detection on the Devices tab is approximate (MAC based); some phones
  may appear as other devices, and some phones hide MAC addresses entirely.
- App data (signal map, speed diary, known devices) stays on the phone and
  is excluded from cloud backup.
