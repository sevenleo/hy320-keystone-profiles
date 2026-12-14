# Changelog

All notable changes to Keystone Profiles are documented in this file.
This project adheres to [Semantic Versioning](https://semver.org/).

## Unreleased

## 3.1.0
-c redesign UI and streamline profile actions
- Unified entry screen and profile list into one D-pad friendly view with dark and light palettes, rounded cards, and high-contrast focus states.
- Added inline **Rename** and **Delete** buttons on each profile row (Delete asks for a simple confirmation).
- Reduced **Apply** and **Undo** to a single confirmation dialog (`Apply & Open Zoom` / `Restore & Open Zoom`) that opens the stock Zoom screen directly and verifies the projected image on return.

## 3.0.0
-c first public release
- First public release of Keystone Profiles (`io.github.sevenleo.keystoneprofiles`), tested on the HY320 with firmware H713M-android11-v1.0.
- Named geometry profiles: save the projected geometry, apply with backup, read-back and Undo, rename, delete, export to `Download/` and import through the file picker.
- Projected-image check against the original app's mirror properties.
- Remote-friendly key grid for names, dark theme by default, TV launcher entry with banner.
- Export files of earlier development builds (format `tcorrection-mod-profiles`) still import.
