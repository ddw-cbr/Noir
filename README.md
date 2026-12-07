# Noir

A minimal, all-black Android launcher with white text. Noir is a modified version of
[Olauncher](https://github.com/tanujnotes/Olauncher) by Tanuj, released under the same
license (GPLv3). The original README is kept in [OLAUNCHER_README.md](OLAUNCHER_README.md).

## Changes compared to Olauncher

- Minimal text widgets: weather (temperature only), calendar, music, next alarm, battery, note
- Regular Android widgets, optionally shown in black & white or inverted
- Widget stacks: several widgets (also from different apps) in one spot, swipe sideways to switch
- 27 fonts, all with full Cyrillic support, and an adjustable clock size
- Folders, up to 15 apps on the home screen
- Optional icon-only column (up to 8 apps) on the other half of the home screen, with Noir's own
  thin line icons (original symbols, not the apps' logos) and a letter icon for other apps
- Configurable gestures: swipe left/right/up/down and double tap
  (app, app list, recent calls, notifications, lock screen, web search, settings)
- Letter index beside the app list with a wave animation
- While charging, a thin battery symbol under the screen time keeps filling up
- Whole home screen rows are tappable
- While charging, the home screen gently "breathes": text eases from light to regular weight and back
- Settings export and import (JSON file)
- Bulgarian translation
- Removed: daily online wallpapers, links to the original author's sites and Play Store pages,
  review/share prompts
- New name, package id (`app.noir.launcher`) and icon

## Editions

- **full** – everything; uses an accessibility service (only to lock the screen with a gesture)
  and a notification listener (only for the music widget)
- **lite** – without those two services, so Google Play Protect lets it be sideloaded;
  no music widget, screen lock through device admin instead

Build: `./gradlew assembleFullRelease` or `./gradlew assembleLiteRelease`.
Release signing reads `keystore.properties` (not in the repository).

## Privacy

No analytics, no ads. Network requests go to Open-Meteo for the weather (only the chosen location is sent),
and to DuckDuckGo when a search starting with `!` is typed in the app list. Noir has no accounts or sign-in.

## Credits and licenses

- Code: GPLv3, see [LICENSE](LICENSE). Based on Olauncher © Tanuj and contributors.
- Weather data: [Open-Meteo.com](https://open-meteo.com/), CC BY 4.0.
- Built-in app icons (about 500, in `app/src/main/assets/arcticons/`): [Arcticons](https://github.com/Arcticons-Team/Arcticons)
  by Donnnno and contributors, [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/), unchanged.
  SVG rendering: [AndroidSVG](https://github.com/BigBadaboom/androidsvg), Apache 2.0.
- Fonts: SIL Open Font License 1.1 (Ubuntu: Ubuntu Font Licence 1.0).
  License texts are in `app/src/main/assets/fonts/licenses/`.
