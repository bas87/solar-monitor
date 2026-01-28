# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build Commands

```bash
# Build debug APK (Windows)
setup-and-build.bat

# Or manually:
powershell -Command ".\gradlew.bat assembleDebug"
```

APK output: `app\build\outputs\apk\debug\app-debug.apk`

## Install on Android TV

Copy APK to USB drive and install via file manager on TV.

## Architecture

SolarMonitor - Native Android TV app using Solax Cloud API for solar monitoring data.
Package: `com.solarmonitor.tv`

**Main Components:**
- `MainActivity.kt` - Single activity, handles API calls and settings
- `SunArcView.kt` - Custom sun position arc with power display
- `ApplianceIndicatorsView.kt` - Shows which appliances can run on current solar
- `SunCalculator.kt` - Calculates sunrise/sunset times
- `activity_main.xml` - Fullscreen light theme TV layout

**Localization:**
- `values/strings.xml` - English (default)
- `values-cs/strings.xml` - Czech

**API:**
```
GET https://www.solaxcloud.com:9443/proxy/api/getRealtimeInfo.do?tokenId={TOKEN}&sn={SN}
```

**Key response fields:**
- `acpower` - Solar power (W)
- `soc` - Battery %
- `batPower` - Battery power (W)
- `feedinpower` - Grid power (positive = export, negative = import)
- `yieldtoday` / `yieldtotal` - Energy production (kWh)

**Sample response:** Run `.\api-test.ps1` to fetch live data and save to `api-test.json`.

## Requirements

- Java JDK 17+
- Android SDK (auto-downloaded by setup-and-build.bat)
- Target: Android TV / Leanback devices (minSdk 21)
