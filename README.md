# BonVoyage

A personal Android vessel-tracking dashboard for a landscape-mounted Lenovo Tab M10 HD (2nd Gen).

## Current status
This is the initial Android project foundation and dashboard UI. Live AIS providers, vessel lookup, image licensing/cache, persistence, and scheduled refresh are not connected yet.

## Requirements
- Android Studio with JDK 17
- Android SDK 35
- Android 10 (API 29) or newer

## Build
Open this repository in Android Studio and sync the Gradle project. The app module is `app`.

## Planned features
- One-time IMO setup, editable in Settings
- Vessel name and licensed vessel photograph
- Last port, departure, next port, ETA, and voyage progress
- Readable underway / anchored / moored / unavailable status
- Three daily background refreshes plus manual refresh
- Local caching and source/report timestamps
- Provider abstraction so authorised data sources can be changed independently

No AIS API credentials are committed to this repository.
