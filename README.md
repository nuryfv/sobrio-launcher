<div align="center">

<img src="docs/images/logo.svg" alt="Sobrio logo" width="112">

# Sobrio Launcher

**A calm, lightweight and configurable home screen for Android tablets.**

[![License: MIT](https://img.shields.io/badge/License-MIT-E0A458.svg)](LICENSE)
![Android 6.0+](https://img.shields.io/badge/Android-6.0%2B-3DDC84.svg?logo=android&logoColor=white)
![Version 0.3](https://img.shields.io/badge/Version-0.3-1B3145.svg)
![Dependencies: none](https://img.shields.io/badge/Dependencies-none-555B60.svg)
[![PRs welcome](https://img.shields.io/badge/PRs-welcome-F0321E.svg)](#contributing)

[Features](#features) · [Install](#install) · [Usage](#usage) · [Privacy](#privacy-and-permissions) · [Build](#build-from-source) · [Contributing](#contributing)

<img src="docs/images/glass.png" alt="Glass style: analog clock, weather, calendar, photo and other translucent cards over a navy grid background, with a dock below" width="880">

</div>

Sobrio (Spanish for *sober, understated*) replaces your tablet's home screen with one that stays out of the way. It started on a Lenovo tablet and is designed to work on any other. The whole app is about 120 KB of plain Java, with no third-party libraries and no background services.

## Features

### Three home styles

| Style | What it looks like |
|---|---|
| **Classic** | A large clock, the date and your favorite apps. Nothing else. |
| **Dots** | Dot-matrix type, dark cards, a search pill and a round dock. |
| **Glass** | Translucent cards on a grid background, an analog clock, a month calendar and a glass dock. Comes in navy, graphite, forest green and plum. |

Each card style keeps its own layout, so you can switch between them without losing anything.

<div align="center">
<img src="docs/images/dots.png" alt="Dots style: dot-matrix clock, weather, battery, schedule and other cards on a gray background" width="880">
</div>

<sub>Images are rendered from the app's own card-drawing code with sample data. The background, dock and photo are mock-ups.</sub>

### Make it yours

- **Cards:** clock, weather, calendar, schedule, battery, music controls, screen time, storage, quick access and a personal message. The month calendar and digital time cards are only in Glass.
- **Android widgets** from your installed apps, next to Sobrio's own cards.
- **Pages, photos and single apps** in the Dots and Glass styles. PNG photos with a transparent background show as cut-outs.
- **Appearance:** light, dark and pure black themes, wallpaper or solid background, icon and text sizes, columns and orientation.
- **App list:** instant search that ignores accents, plus renamed and hidden apps.
- **Portable setup:** save your configuration to a file and load it on another tablet.
- **Languages:** English and Spanish.

### Light by design

- Cards are drawn directly on the screen, without bundled images or fonts.
- Data is refreshed only while the home screen is visible, and only for the cards you use.
- Photos are stored as reduced copies.

Android widgets are updated by their own apps, so their battery use depends on the ones you add.

## Install

Prebuilt APKs will be published on the [Releases](https://github.com/nuryfv/sobrio-launcher/releases) page. Until then, [build it from source](#build-from-source).

1. Copy the APK to your tablet and open it. Android asks you to allow the installation.
2. Open **Sobrio** and touch and hold the background to reach its settings.
3. Tap **Use as home screen** and choose Sobrio.
4. Pick your look under **Home style**.

To go back to your previous launcher, open Android's settings and look for the default home app.

## Usage

| Gesture | Action |
|---|---|
| Swipe up | All apps |
| Swipe down | Search, with the keyboard open |
| Swipe sideways | Change page (Dots and Glass) |
| Touch and hold the background | Settings in Classic; add and edit menu in Dots and Glass |
| Touch and hold a card | Move, resize or remove it |
| Touch and hold an app in the dock or app list | Pin, move, rename, hide or see its info |
| Type on a physical keyboard | Search |

### Two docks on screen?

Large tablets can show a system taskbar below Sobrio's dock. It belongs to the original launcher, so Sobrio cannot remove it. **Settings › Display › Remove icons from the system bar** explains how to empty it and keep only the navigation buttons. You can also turn off Sobrio's own dock.

Do not disable the original launcher: on many tablets the navigation gestures and recent apps depend on it.

## Privacy and permissions

Sobrio has no ads, analytics or accounts. Calendar and usage data never leave the tablet.

| Permission | Used for | When |
|---|---|---|
| Internet | Weather, and searching for your city | Only after you use the Weather card, normally once an hour at most |
| Calendar (read) | Schedule card | Only if you allow it from the card |
| Usage access | Screen time card | Only if you turn it on from the card |

Weather data comes from [Open-Meteo](https://open-meteo.com/), whose free API is for non-commercial use. Sobrio sends it the coordinates of the city you choose, never the tablet's location.

## Build from source

### Android Studio or Gradle

Open the folder in Android Studio, or run:

```bash
./gradlew assembleDebug
```

You need JDK 17 or later and the Android SDK (platform 34).

### Without the Android SDK

On Debian or Ubuntu, a script builds the APK using distribution packages only:

```bash
sudo apt install openjdk-21-jdk-headless aapt apksigner zipalign dalvik-exchange libandroid-23-java
./build.sh
```

It signs with a throwaway local key. To use your own, set `SOBRIO_KEYSTORE`, `SOBRIO_KEYSTORE_PASSWORD` and, if the alias is not `sobrio`, `SOBRIO_KEY_ALIAS`. The Gradle release build reads the same variables.

> [!IMPORTANT]
> Android only installs an update signed with the same key as the installed version. Keep your release key private and backed up, and never commit it.

### Tests and previews

```bash
./test.sh       # unit tests for the app's logic
./preview.sh    # draws the cards to build/preview-*.png, no device needed
```

## Project structure

All sources are in [`app/src/main/java/app/sobrio/launcher`](app/src/main/java/app/sobrio/launcher).

| File | Responsibility |
|---|---|
| `HomeActivity` | Home screen, Classic style and app list |
| `CardHome` | Dots and Glass styles: pages, cards, widgets, photos, editing and dock |
| `CardArt`, `GlassArt`, `DotFont` | Drawing the cards and the dot-matrix type |
| `CardFeed` | Data for the cards: weather, calendar, usage, battery |
| `CardBoard`, `CardFrame`, `CardView` | Card layout and touch handling |
| `Logic` | Settings definitions, search, layout and other rules with no Android code |
| `Config` | Saving, exporting and importing settings |
| `AppRepo` | Installed apps and their icons |
| `SettingsActivity` | Settings screen |

To add a setting, declare it in `Logic.SPECS`, add its row in `SettingsActivity` and read it where you need it.

## Contributing

Anyone is welcome to contribute: bug reports, ideas, translations, new cards and code.

1. Fork the repository and create a branch from `main`.
2. Make your change and keep the pull request focused on one thing.
3. Run `./test.sh`, and `./preview.sh` if you changed how a card looks.
4. Open a pull request saying what changed and which device and Android version you tested on. Screenshots help with visual changes.

A few guidelines keep Sobrio small:

- No third-party libraries or background services.
- New permissions need a clear reason and must be optional whenever Android allows it.
- Add new text to both `values/strings.xml` (Spanish) and `values-en/strings.xml` (English).

Existing code comments are in Spanish. Comments and pull requests are welcome in either language.

For larger changes, please [open an issue](https://github.com/nuryfv/sobrio-launcher/issues) first so we can agree on the approach.

## Project status

Sobrio is young. Version 0.3 introduces the Glass style, pages and photos, and still needs testing on real tablets. If something looks wrong on yours, please report it with the model, the Android version and a screenshot.

## License

Released under the [MIT License](LICENSE). By contributing, you agree that your contributions are licensed under the same terms.
