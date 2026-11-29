# Changelog

All notable changes to Hebrew Calendar are listed here, newest first.
Version codes match `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`,
which is what F-Droid shows.

## 1.29 (version code 36)

### Fixed
- A settings file shared from WhatsApp or another chat app now lists Hebrew Calendar among the apps, opening the import preview. A file that is not settings is told so.

## 1.28 (version code 35)

### Added
- **Share settings**: Settings → Backup & share → Share settings sends your settings to another phone as a QR code, a code to copy and paste, or a file. You choose what goes: settings and shul times by default, your city and personal dates only if you tick them. Personal dates go by file only, never in a QR code.
- **Import**: scan a QR code (the camera is asked for only then), read one from a picture, open a file or paste a code. A preview shows what was found, with a tick for each part; personal dates can be added to yours or replace them. Codes are compact (a heavily customised phone is about 400 characters) and work between versions: an older app ignores options it does not know.
- **One Siddur section** in Settings, in two groups, Daily prayers and Special occasions. One tick per prayer fills the day sheet's Siddur list, the notification buttons and a new chip on the date widget for the prayer open now. New emojis: 🍞 Birkat Hamazon, 🍇 After-blessings, 🧳 Tefilat HaDerech, 💍 Sheva Brachot; Havdalah is now 🔥.
- **Shul times take lessons** (a topic and a time), listed apart on the card.
- **Siddur on the day sheet** lists the day's prayers in the same two groups, with an expandable link and its own glyph; glyphs now start each learning row and each widget line.

### Changed
- The Shabbat card shows sunset and Havdalah by default; morning zmanim are an option and Rabbeinu Tam is gone.
- Commentaries start folded.

### Fixed
- Tanya opened chapter 1 on title-page, approbation and foreword days.

## 1.27 (version code 34)

### Added
- **Shabbat share card**: from the day sheet, the share icon on the candle-lighting or Havdalah
  line (or "Share Shabbat times") makes a card of the coming Shabbat or Yom Tov run for your city:
  parsha, dates, candle lighting and sunset for each eve ("not before" on second nights), Havdalah
  by your opinion, your shul's times and lessons, and notes for a fast, Shabbat Mevarchim and a
  clock change. Send it as an image, as text, or both; in English or Hebrew; Night or Print look,
  or print it. Morning zmanim can be added. An optional "via Hebrew Calendar" credit. It is made
  on the phone; nothing is uploaded.
- **Shul times**: Settings → Shul times lists your shul's prayers and **lessons** (a topic and a
  time), each a fixed time or a rule (sunset, candle lighting, Havdalah or sunrise, plus or minus
  minutes) on the eve or the day. Rules are recalculated weekly; the list is in the settings backup.
- **Hebrew city names** on the Hebrew card.
- **Special-day readings**: Rosh Chodesh, Chanukah, fasts, Purim and every Yom Tov day show a
  "Today's reading" row on the day sheet. The Parsha pick opens it, aliyot folded, the first open;
  Yom Tov and fast-day haftarot and Edot HaMizrach variants are included. A "This week: <parsha> ›"
  link leads to the weekly parsha, and back. The notification and widget name the day's reading.
- **The five Megillot** (Esther, Eicha, Shir HaShirim, Ruth, Kohelet) open whole from a
  "Megillah" row on their days; the maftir shows as its own block on Shabbat Rosh Chodesh and Chanukah.
- **Siddur at the table**: a collapsible "Siddur" section on the day sheet with Birkat Hamazon, the
  after-blessings, Tefilat HaDerech, Sheva Brachot and Kiddush (Friday night, Shabbat day, Yom Tov
  evening and day) while they apply, from your nusach, with a note where a text comes from another.
  Choose which prayers it lists in Settings → Siddur. It has its own glyph.
- **Kiddush button** in the notification while it is said (from candle lighting, or nightfall when
  the eve is itself Shabbat or Yom Tov; by day, from three hours after sunrise to mincha gedola),
  with its own switch. At most three prayer buttons show, Kiddush ahead of Arvit and Bedtime Shema.
- **Offline**: the next seven days' readings and the siddur texts are downloaded ahead.
- **Glyphs** now start each learning pick on the day sheet and each line of the widget.

### Changed
- Every commentator in the commentary popup starts folded; tap a name to load it.

### Fixed
- Tanya opened chapter 1 on days whose lesson is a title page, approbation or foreword; it now
  opens that section, with its own heading.

## 1.26 (version code 33)

### Added
- **Five learning picks**: Tehilim, Parsha, Haftarah, Tanya and Daf Yomi, chosen in Settings or the
  reader's ⚙ row; the widget, notification, day sheet and offline downloads follow them.
- **Daf Yomi** in a reader of its own with a tractate/daf navigator (William Davidson Edition, Koren,
  CC BY-NC, via Sefaria), and a **Haftarah glyph**.
- **Reader segments**: each pick scrolls as its own segment; display options are global and hidden
  where they do not apply; parsha aliyot fold, today's open.
- **Notification learning items** show a glyph and reference, wrap to two rows, and go glyph-only
  when tight; a small widget shows a row of glyphs.
- **Personal dates**: yahrzeit, Hebrew birthday (bar/bat mitzvah at 13/12) and wedding, entered by
  Gregorian date (with "after sunset") or Hebrew date, recurring on the Hebrew date. A rose dot on
  the calendar and month widget, a day-sheet list, a notification on the day (from the evening
  before for a yahrzeit), and advance reminders you can silence per occurrence. Kept in the backup.
- **Chanukah candle count**: "Chanukah 🕯️3" on each of the eight days.
- **Commentaries on a long-press** of a verse or daf passage (Rashi, Ramban, Ibn Ezra, Tosafot,
  Steinsaltz and more, from Sefaria); Tanya has none.
- **Havdalah** in the day sheet and on the widget opens the Havdalah text.

### Changed
- Chitas is part of the picks (Tehilim + Parsha + Tanya); existing users are moved over.
- Scrolling on works in every reader, including the Haftarah into neighbouring books; loading the
  previous chapter takes a longer pull. Segment labels move under their glyphs when crowded.

### Fixed
- Edot HaMizrach Havdalah no longer repeats its title; widgets follow settings changes at once;
  glyph sizes match across widget and notification.

## 1.25 (version code 32)

- The navigator has layouts for the **Haftarah** (Prophets: Early, Later, Twelve, then book and
  chapter) and **Tanya** (five parts, then chapter); Chitas has a **‹ Chitas** button to return.
- **Tanya scrolls on** into the next chapter and part.
- Loading by scrolling is less sensitive: a deliberate pull against the end, once per touch.

## 1.24 (version code 31)

- **Month-calendar widget**: Hebrew or Gregorian month, both dates in every cell, ‹ › and Today,
  a date navigator on the heading, an עב / EN toggle; a tap opens that day's sheet.
- The date widget shows the **candle-lighting and Havdalah** line when relevant, and glyphs on its buttons.
- The **Chitas reader** is a three-part toggle (Chumash, Tehillim, Tanya) showing the Tanya
  lesson in full; notification buttons use the full width; the navigator is calmer.

## 1.23 (version code 30)

- The day sheet ends with a **Chitas** link for the viewed day.

## 1.22 (version code 29)

- **Daily Chitas** (חת״ת): a button opens the day's Chumash, Tehillim and Tanya as three foldable
  sections; off by default; follows the Hebrew day (nightfall) and downloads ahead. Tanya text:
  Kehot Publication Society (CC BY-NC 4.0), via Sefaria.
- Separate widget and reader **transparencies** (linked by default).
- Candle lighting and Havdalah handle Yom Tov beside Shabbat better; prayer instructions are
  styled apart; zmanim rows are right-to-left in Hebrew; zman alarms drive the date refresh.

## 1.21 (version code 28)

- **Chabad custom** (Nusach Ari, per Siddur Torah Or) beside Ashkenaz, Sefard and Edot HaMizrach;
  Shabbat-day services, Havdalah and candle lighting use Sefard.
- **About** section in Settings; first-run setup offers **Do Not Disturb** access.
- Prayers show one paragraph per line; the custom setting is a short list.

## 1.20 (version code 27)

- Prayers **fold by section**; Ashkenaz's small sections merge into the main parts.
- **Birchot HaShachar** runs from Modeh Ani through Birkat Kohanim; weekday Arvit drops Birkat
  HaLevana and Kriat Shema al HaMita.
- **Prayers work offline** after the first download, and are fetched ahead for your custom.

## 1.19 (version code 26)

- **Siddur at prayer times**: while a prayer's time is open, the notification offers it from your
  custom's siddur: Birchot HaShachar, Shacharit, Mincha, candle lighting, Havdalah, Arvit and
  Kriat Shema al HaMita, each chosen in Settings.
- Candle lighting shows two candles; notification times follow the 12/24-hour setting; option
  pills no longer wrap unevenly.
- Fixed "PM 6:12" in Hebrew and siddur texts whose title does not start with "Siddur".

## 1.18 (version code 25)

- **Date navigator**: tap the month heading to jump anywhere (Hebrew/Gregorian, year stepper,
  month grid with Adar I/II) and return with Today.
- **Custom (Nusach)** setting: Ashkenaz, Sefard or Edot HaMizrach; Birkat HaLevana continues through Aleinu.
- **Settings backup** to and from a JSON file; **tap a verse** to flip it between Hebrew and English.
- Fixed the Hebrew/Gregorian toggle landing on the wrong month.

## 1.17 (version code 24)

- **First-run setup** asks for notifications and approximate location; allowing location saves the nearest city.
- **Sun arc**: sunrise right, sunset left, travelled path bright, sunset countdown. The **moon**
  phase comes from the moon's age, not the Hebrew day.
- The **Jerusalem compass** corrects for magnetic declination and no longer jitters.

## 1.16 (version code 23)

- Fixed the Birkat HaLevana badge opening an empty reader.

## 1.15 (version code 22)

Everything since 1.12; 1.13 and 1.14 were never published.

- **Calendar screen**: a translucent month grid (Hebrew or Gregorian) with both dates and dots for
  holidays, fasts and Rosh Chodesh; a day sheet with zmanim and reader links. Settings moved behind ⚙.
- **Shabbat and Yom Tov**: candle lighting with a countdown (18/20/30/40 min), Havdalah by opinion
  (8.5°, 42, 50, 72 min), a Shabbat Shalom banner.
- **Sun, moon and direction**: sun arc with sha'ah zmanit, moon phase, Birkat HaLevana, Jerusalem compass.
- **Reader**: Tehillim/Torah switch, continuous scrolling, the week's haftarah, a navigation dial.
- **Offline downloads** of upcoming Tehillim and parsha; **fast times**; widget opacity 10%–100%;
  a new themed launcher icon.
- English text is now the JPS Tanakh (2023); the navigation overlay reads right to left in Hebrew.
- Fixed "Can't load widget" on OnePlus, cut-off zmanim in the notification, missing aliyot verses,
  and stacked calendar overlays.
- Releases are now release-signed so F-Droid can verify them (the 1.12 asset was a debug build,
  which is why F-Droid stayed on 1.3).

## 1.12 (version code 19) — 2026-09-01

- Built-in Sefaria reader: daily Tehillim and weekly parsha buttons, RTL text, pinch zoom, nikkud
  and te'amim, Hebrew numerals; **Tikkun mode** (STaM script in the Torah-scroll layout);
  aliyot view, petucha/setuma spacing, the customary Elul Tehillim; offline cache.

## 1.3 (version code 4) — 2026-06-17

- Last version on F-Droid before 1.15.

## 1.2 (version code 3) — 2026-05-24
## 1.1 (version code 2) — 2026-04-27

## 1.0 (version code 1) — 2026-04-27

- Initial release: Hebrew date on the lockscreen and widget, holidays, Shabbat, parsha, Omer,
  zmanim via KosherJava, Diaspora and Israel modes, Hebrew and English.
