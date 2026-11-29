# Hebrew Calendar
### Android App — Kotlin + Jetpack Compose

A Hebrew (Jewish) calendar for Android 8+: the date, holidays, parsha and zmanim on the
lockscreen and home screen, a month calendar, Shabbat times and cards, a siddur for the table,
and a built-in Torah, Tehillim, Tanya and Daf Yomi reader.

[<img src="https://f-droid.org/badge/get-it-on.png" alt="Get it on F-Droid" height="72">](https://f-droid.org/packages/com.hebrewcal/)

Also on [GitHub Releases](https://github.com/attam5740/hebrewcal-android/releases).
See the [changelog](CHANGELOG.md) for what is new.

---

## Features

- **Hebrew date** in Hebrew (`כ״ב ניסן תשפ״ו`) or English (`22 Nisan 5786`)
- **Holidays** with Israel / Diaspora rules; **fast days** with start and end times; the weekly
  **parsha**, and the day's own Torah reading on Rosh Chodesh, Chanukah, fasts, Purim and Yom Tov
- **Zmanim** — you choose exactly which times to show
- **Lockscreen notification** — persistent and visible when locked
- **Home screen Glance widgets** — a resizable date widget with adjustable transparency, and a
  month-calendar widget with its own navigator
- **Shabbat and Yom Tov** — candle lighting with a live countdown, Havdalah by your opinion,
  and a Shabbat Shalom banner
- **Shabbat card** — share the coming Shabbat or Yom Tov run for your city as an image, as text,
  or both, in English or Hebrew, Night or Print look; it includes your shul's times and lessons
  and is made on the phone
- **Shul times** — your shul's prayers and lessons, each a fixed time or a rule (sunset, candle
  lighting, Havdalah, sunrise, plus or minus minutes), recalculated weekly
- **Siddur** — one Settings section, Daily prayers and Special occasions, from your nusach
  (Ashkenaz, Sefard, Edot HaMizrach or Chabad) via Sefaria. Your ticks fill the day sheet's Siddur
  list (Kiddush, Birkat Hamazon, Sheva Brachot...), the notification buttons while a prayer's time is
  open, and a chip on the date widget
- **Share settings** — send your settings (and shul times, city or personal dates if you choose) to
  another phone by QR code, pasted code or file, and import with a preview; codes work across versions
- **Sun, moon and direction** — a sun arc with sunset countdown and sha'ah zmanit, the moon
  phase, the Birkat HaLevana window, and a compass to Jerusalem
- **Calendar screen** — a full month grid (Hebrew or Gregorian); tap a day for its holidays,
  zmanim, readings, siddur and learning picks
- **Learning picks** — any of Tehilim, Parsha, Haftarah, Tanya and Daf Yomi, followed by the
  widget, notification, day sheet and offline downloads
- **Segmented reader** — one translucent Sefaria-backed reader, a segment per pick: RTL text,
  pinch-to-zoom, nikkud/te'amim, Hebrew/English, foldable aliyot, a navigation dial, original
  petucha/setuma spacing, continuous scrolling, and commentaries on a long-press (folded by default)
- **Personal dates** — yahrzeit, Hebrew birthday and wedding, with reminders; **Chanukah** candles
- **Tikkun mode** — unvocalized STaM text in the 42-line Torah-scroll layout (tikkun.io data)
- **Offline downloads** — upcoming readings and siddur texts are fetched ahead on Wi-Fi
- **Settings backup** and a short **first-run setup**

Tanya: Kehot Publication Society (CC BY-NC 4.0). Talmud: William Davidson Edition (Koren),
CC BY-NC. Both via Sefaria.

---

## Architecture

```
app/
├── data/       # KosherJava calendar and zmanim, UserPreferences (DataStore), Shabbat times and card,
│               # shul times, siddur table texts, Sefaria API with disk cache, learning picks,
│               # Daf Yomi, reader windows, prefetch planning
├── service/    # CalendarNotificationService (foreground), MidnightUpdateWorker, TextPrefetchJob
├── receiver/   # Boot, DateChange and ZmanAlarm receivers
└── ui/
    ├── notification/  # RemoteViews notification builder
    ├── widget/        # Glance date and month widgets, date navigator
    ├── calendar/      # Month grid, day sheet, sun arc, Jerusalem compass
    ├── reader/        # Segmented reader, learning toggles and glyphs, aliyah folds
    ├── share/         # Shabbat card renderer and share sheet (settings sharing is in settings/ and data/SettingsShare)
    ├── settings/      # Settings, zmanim checklist, shul times
    └── theme/         # Material3 dark/light (gold + parchment)
```

---

## Hebrew Calendar Library

Uses **KosherJava** (`com.kosherjava:zmanim:2.4.0`): `JewishCalendar` (date, holidays,
Israel/Diaspora), `HebrewDateFormatter`, `ComplexZmanimCalendar` (zmanim) and `GeoLocation`.

---

## User Settings

| Group | Setting | Options | Default |
|---|---|---|---|
| Calendar | Language | English / Hebrew | English |
| | Holiday location | Diaspora / Israel | Diaspora |
| | Show parsha, Gregorian date | On / Off | On |
| Zmanim | Show zmanim | On / Off | Off |
| | Time format | 12-hour / 24-hour | 12-hour |
| | Location source | GPS / manual city | GPS |
| | Selected zmanim | Per-zman checklist | 8 defaults |
| Shabbat | Dynamic lockscreen | On / Off | On |
| | Candle lighting | 18 / 20 / 30 / 40 min before sunset | 18 |
| | Havdalah | 8.5° / 42 / 50 / 72 min (Rabbeinu Tam) | 8.5° |
| | Celestial arc | On / Off | On |
| Siddur | Prayers on the day sheet, notification and widget | Per-prayer checklist | All |
| Reader | Download ahead | Off / Wi-Fi / Any network | Wi-Fi |
| | Tehillim / Parsha ahead | 3 d–2 wk / 1–6 wk | 1 wk / 3 wk |
| | Widget opacity | 10%–100% | 60% |

**Default zmanim:** Alot HaShachar, HaNetz, Sof Zman Shema and Tefilla (GRA), Chatzot, Plag
HaMincha, Shkiah, Tzet HaKochavim. **Also available:** Misheyakir, Sof Zman Shema and Tefilla
(MGA), Mincha Gedola, Mincha Ketana, Tzet (Rabbeinu Tam), and Candle Lighting, Havdalah and
Havdalah (Rabbeinu Tam) on the relevant days.

---

## Lockscreen Delivery

Android 5+ removed lockscreen widgets, so the app uses a **persistent foreground notification**
(`ongoing`, `VISIBILITY_PUBLIC`). Collapsed: Hebrew and Gregorian date, holiday, next zman.
Expanded: also the parsha and your zmanim, with past and upcoming highlighted.

**Updates:** a midnight `AlarmManager` alarm with a daily `WorkManager` backup; an exact alarm
per selected zman; `DATE_CHANGED`/`TIMEZONE_CHANGED` and `BOOT_COMPLETED` receivers; and a direct
`startForegroundService()` from settings changes.

---

## Permissions

| Permission | Required for |
|---|---|
| `POST_NOTIFICATIONS` | The notification (Android 13+) |
| `FOREGROUND_SERVICE`, `..._SPECIAL_USE` | Persistent notification service |
| `RECEIVE_BOOT_COMPLETED` | Restart after reboot |
| `SCHEDULE_EXACT_ALARM`, `USE_EXACT_ALARM` | Precise zman timing |
| `ACCESS_COARSE_LOCATION` | One-time nearest city for zmanim (optional) |
| `ACCESS_NOTIFICATION_POLICY` | Staying visible in Do Not Disturb (optional) |
| `CAMERA` | Scanning a settings QR code, only when you tap Scan (optional) |
| `INTERNET` | Fetching texts from Sefaria |
| `WAKE_LOCK` | Alarm delivery |

No precise location, network-state or vibration permission. The compass uses the rotation
sensor, which needs none.

---

## Getting Started

Needs Android Studio Hedgehog or newer, JDK 17+, min SDK 26, target SDK 34.

```bash
git clone https://github.com/attam5740/hebrewcal-android.git
cd hebrewcal-android
./gradlew assembleDebug testDebugUnitTest
adb install app/build/outputs/apk/debug/app-debug.apk
```

---

## Releasing

F-Droid builds every tag from source and compares it with the APK on the GitHub release
([reproducible builds](https://f-droid.org/docs/Reproducible_Builds/); recipe in
[`metadata/com.hebrewcal.yml`](metadata/com.hebrewcal.yml)). A release reaches F-Droid only if:

1. `versionCode` and `versionName` are bumped in `app/build.gradle`, and
   `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` exists (500 characters at most).
2. The tag is `v<versionName>` and points at the commit the APK was built from.
3. The asset is named `Hebrew-Calendar-v<versionName>.apk`.
4. It is a **release** build of a clean checkout of that tag, signed with the release key.

```bash
git worktree add /tmp/hebrewcal-release v1.28 && cd /tmp/hebrewcal-release
./gradlew assembleRelease
scripts/release.sh app/build/outputs/apk/release/app-release-unsigned.apk 1.28
gh release create v1.28 dist/Hebrew-Calendar-v1.28.apk --title v1.28
```

`scripts/release.sh` refuses debug builds and checks the signing certificate. The keystore and
its password never belong in the repository.

---

## Holiday Priority

The notification shows the highest-priority label: Major Yom Tov; Chol HaMoed and Hoshana Raba;
Rosh Chodesh; fast days; minor holidays (Chanukah, Purim, Lag B'Omer…); Shabbat; none.

---

## Extending

**New zman:** add a `ZmanimKeys` constant and `displayName()`, the `ComplexZmanimCalendar` call in
`ZmanimRepository`, and an entry in `ZmanimSelectionScreen`. **New holiday:** a `when` branch in
`HebrewCalendarRepository.getHolidayInfo()` and its Hebrew name in `translateHolidayToHebrew()`.

---

## License and credits

MIT License. KosherJava is LGPL v2.1 ([source](https://github.com/KosherJava/zmanim)).

- **Text**: [Sefaria API](https://developers.sefaria.org/) — Hebrew from *Miqra according to the
  Masorah* (CC-BY-SA), English from *THE JPS TANAKH: Gender-Sensitive Edition* (CC-BY-NC); cached
  on the device.
- **Scroll layout**: [tikkun.io](https://github.com/akivajgordon/tikkun.io) (MIT).
- **STaM font**: *Stam Ashkenaz CLM* from [Culmus](https://culmus.sourceforge.io/) (GPL, font exception).

`INTERNET` is used only to fetch these texts; the calendar, zmanim, notification and widget work offline.
