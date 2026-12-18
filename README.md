# Since When?

Android app to note when you last changed something and see how long it has been. One screen, no
accounts, no internet and no cloud backup: the data stays on the phone.

This is my own personal app. I published it because someone might find it useful, not because it is
a product: it has no roadmap, no support and no analytics.

[Versión en español](README.es.md)

## Screenshots

The list, in light and dark theme:

<img src="docs/capturas/lista-claro.png" width="240" alt="List in light theme"> <img src="docs/capturas/lista-oscuro.png" width="240" alt="List in dark theme">

The menu and the new tracker dialog:

<img src="docs/capturas/menu.png" width="240" alt="Menu"> <img src="docs/capturas/nuevo-seguimiento.png" width="240" alt="New tracker">

## What it does

- List of trackers with the time elapsed in days, hours and minutes.
- New tracker with a name, a start date (now or earlier, never in the future) and an optional alert.
- Reset the counter, edit and delete, each with a confirmation.
- One alert per tracker: it tells you when it reaches the days you choose.
- Light, dark or system theme, picked in the menu.
- In English and in Spanish. English is the base language, so any other phone opens it in English;
  on Android 13 or later the menu has a language setting with System, English and Español.

## Installation

1. Download the APK of the latest version (Releases).
2. Open it on the phone and accept installing from that source.
3. Install.

Android 8 or later. No account and no connection needed.

## Permissions

- Notifications: for the alerts. Requested on Android 13 or later, when you set the first alert.
- Restart the phone: to reschedule the alerts when you turn it on.

## The alert

It fires when the counter reaches the days you set, once per cycle; resetting the counter, changing
the date or changing the days arms it again. It is not exact: Android can delay it by a few minutes,
especially with the phone in deep sleep.

## Export and import

It exports and imports all the trackers in an XML, to move them to another phone or keep a copy.

## Build

It needs a JDK 17 and the Android build-tools 35; `build.sh` does everything without Gradle:
`ANDROID_SDK=/path/to/sdk JAVA_HOME=/path/to/jdk17 ./build.sh`.

## License

MIT. See [LICENSE](LICENSE).

If you fork it, drop me a line here (open an issue), it will make my day.
