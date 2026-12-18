# HTC Weather

A flip clock widget for Android 7.0 and later. The weather comes from [Breezy Weather](https://github.com/breezy-weather/breezy-weather). The optional Persian date appears above the temperature and opens [Persian Calendar](https://github.com/persian-calendar/persian-calendar) when tapped.

**Developer of this edition** — Mehrshad Matinfar

**Bug reports** — Message [@mehrshadmatinfar on Telegram](https://t.me/mehrshadmatinfar) with your phone model, Android version and steps to reproduce the issue. Hide private details from screenshots.

## Setup

1. Install Breezy Weather and add a location.
2. Open **HTC Weather** from the app drawer and grant weather access.
3. Add the Flip Clock widget to your home screen. Choose **Dates and weather text** to adjust sizing or disable the Persian date.
4. For the Persian date, install the standard Persian Calendar app. The widget computes the date locally using Android ICU.

## Building

Run `bash build.sh` on Linux x86-64 with Java 21, Python 3, curl, unzip, and sha256sum. The build downloads pinned inputs, applies this edition’s changes and produces an unsigned APK in the build directory. Sign it using your own Android signing key. An APK signed with a different key requires removing the installed widget first.

The project builds on [BuksaPC’s Breezy edition v1.2.13](https://github.com/BuksaPC/htc-honor-weather-flip-clock/tree/v1.2.13-breezy). The repository contains the custom Java source, manifest customizations and layout generator. The build reuses the upstream APK’s resources and original DEX files. HTC artwork and third-party components remain subject to their respective rights. See LICENSE for the upstream source license.
