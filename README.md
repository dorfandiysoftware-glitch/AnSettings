# AnSettings

A settings hub for Android in Material 3 style, with three layout presets that imitate the general feel of
custom-ROM settings apps (LineageOS, Evolution X, Project Infinity X). No code or assets of those projects are used.

- Opens the real system settings screens (including some hidden ones) with search across all of them.
- With [Shizuku](https://shizuku.rikka.app/) it also toggles Wi-Fi, Bluetooth, mobile data and airplane mode directly,
  and changes animation speed, font size, screen density (DPI), show touches and stay-awake.
- Phone-only workflow: the APK is built by GitHub Actions (artifact `AnSettings-apk`).

## Signing key

`ansettings-test.jks` is a **public test key** (password `ansettings`) committed on purpose so that every CI build is
signed the same way and updates install over each other. Do not trust APKs from anywhere but this repository's builds.

## Status

First version, written without a device at hand: what opens and what toggles on a given ROM has to be checked on the
phone (tested target: Infinix X6882, Android 14).

License: MIT.
