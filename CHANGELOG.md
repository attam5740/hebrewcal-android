# Changelog

All notable changes to Hebrew Calendar are listed here, newest first.
Version codes match `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`,
which is what F-Droid shows.

## Unreleased

### Added
- **Shabbat share card**: from the day sheet, a share icon on the candle-lighting or Havdalah line
  (or a "Share Shabbat times" link on other days) makes a card of the coming Shabbat for your city:
  parsha, both dates, candle lighting and sunset for each eve (one block per eve on a Yom Tov run,
  "not before" on second nights), the morning zmanim you chose, Havdalah and Rabbeinu Tam, your
  shul's times, notes for a fast in the coming week, Shabbat Mevarchim (molad, Jerusalem clock) and
  a clock change, and a footer naming the candle offset and Havdalah opinion. Send it as an image
  (1080x1350 PNG), as text, or both; in English or Hebrew; in a Night or Print look, or print it.
  An optional "via Hebrew Calendar" credit. Nothing is uploaded; it is made on the phone.
- **Shul times**: Settings -> Shul times holds a list, each entry a fixed time or a rule (sunset,
  candle lighting, Havdalah or sunrise, plus or minus minutes) on the eve or the day. Rules are
  recalculated every week, and the list is kept in the settings backup.
- **Hebrew city names**: the built-in cities have Hebrew names, which appear on the Hebrew card.
- **Special-day readings**: on a day with a Torah reading of its own (Rosh Chodesh, Chanukah, the
  fast days, Purim and every Yom Tov day, in the Diaspora and in Israel) the day sheet shows a
  "Today's reading" row above the Parsha row. The Parsha pick opens that reading, with its aliyot
  folded and the first one open. Yom Tov and fast-day haftarot come from the same table, and
  Edot HaMizrach has its own where it differs.
- **The five Megillot**: Esther on Purim, Eicha on Tisha B'Av, and Shir HaShirim, Ruth and Kohelet
  on their festival days get a "Megillah" row and a "Megillat ... ›" link. They open whole, and
  the commentary long-press works in them.
- **Maftir block**: on Shabbat Rosh Chodesh and Shabbat Chanukah the maftir shows as its own block
  below the parsha.
- **Link rows**: a day's reading shows a "This week: <parsha> ›" link to the weekly parsha, which
  links back to the day's reading.
- **Labels**: the notification and the widget name the day's reading on the Parsha item.
- **Offline**: the readings for the next seven days are downloaded ahead together with the parsha.
- **Siddur section**: the day sheet has a "Siddur" section with Birkat Hamazon, the after-blessings
  (Me'ein Shalosh and Borei Nefashot), Tefilat HaDerech and Sheva Brachot, and Kiddush for Friday
  night, Shabbat day, and Yom Tov evening and day, shown only while they apply. Texts come from your
  siddur (Ashkenaz, Sefard, Edot HaMizrach or Chabad). Where a text comes from another nusach, a
  note says so.
- **Kiddush button**: the notification offers Kiddush while it is said. In the evening that is from
  candle lighting, or from nightfall when the eve is itself Shabbat or Yom Tov. By day it is from
  three hours after sunrise until mincha gedola. It has its own switch in Settings. The notification
  keeps at most three prayer buttons, with Kiddush ahead of Arvit and Bedtime Shema.
- **Offline siddur texts**: these texts are downloaded ahead, so they open at the table without a connection.

## 1.26 (version code 33)

### Added
- **Five learning picks**: Tehilim, Parsha, Haftarah, Tanya and Daf Yomi. Choose which ones you
  follow in Settings or in the reader's settings row (⚙), and the widget, notification, day sheet and offline
  downloads all follow your choice.
- **Daf Yomi**: today's daf in a reader of its own, with the text from Sefaria and a navigator
  for tractate and daf. Talmud text: William Davidson Edition (Koren), CC BY-NC, via Sefaria.
- **Haftarah glyph** beside the other learning glyphs, opening the week's haftarah directly.
- **Reader segments**: each pick scrolls as its own segment, with display options (nikkud,
  te'amim, language) global and hidden in segments that lack them. Parsha aliyot fold up, with today's aliyah open.
- **Notification learning items** show a glyph and the reference, and wrap onto two rows when
  they do not fit on one, and go glyph-only when the collapsed row is tight. The widget shows a
  row of glyphs when it is small.
- **Personal dates**: add a yahrzeit, Hebrew birthday (with bar/bat mitzvah at 13/12) or wedding
  date in Settings → Personal dates. Enter the Gregorian date (with "after sunset") or the Hebrew
  one; it recurs on the Hebrew date, following the Adar and 30th-of-month rules. Marked with a rose
  dot on the calendar and month widget, listed in the day sheet (with "+ Add a personal date on
  this day"), and shown in the notification on the day, and from the evening before for a yahrzeit
  ("begins tonight — light a candle").
- **Advance reminders** for personal dates, with a lead time you choose, stay in the notification
  and on the date widget until the date. Each has a 🔕 button to silence it for that occurrence,
  and one alert sounds when the reminder period starts. Personal dates are kept in the settings
  backup file.
- **Chanukah candle count**: "Chanukah 🕯️3" / "חנוכה 🕯️3" on each of the eight days.
- **Commentaries on a long-press**: press and hold a verse of Tehilim, the Parsha or the Haftarah,
  or a passage of the Daf, to see its commentaries from Sefaria (Rashi, Ramban, Ibn Ezra, Radak,
  Tosafot, Steinsaltz and many more). The classic ones open first; tap any other name to load it.
  Tanya has none on Sefaria.
- **Havdalah from the times**: the Havdalah line in the day sheet, and on the widget while it is
  shown, opens the Havdalah text, like the notification's Havdalah button.

### Changed
- **Chitas is now part of the picks**: Tehilim, Parsha and Tanya replace the separate Chitas
  button and its three-part toggle. Existing Chitas users are moved to Tehilim + Parsha + Tanya.
- **Scrolling on** works in every reader again, including the **Haftarah**, which now continues
  into the neighbouring books of the Prophets. Loading the previous chapter at the top takes a
  longer pull than the next one at the bottom, so it does not fire by accident.
- **Reader segment bar**: when the labels do not fit beside the glyphs they move under them in
  small text instead of disappearing.
- **Widget learning glyphs** are larger.

### Fixed
- The Edot HaMizrach Havdalah no longer repeats its title as a grey line under the heading.
- The date and month widgets follow a settings change right away (learning picks, personal dates,
  language); before, a change made soon after another could leave them stale until nightfall.
- The Daf Yomi and Haftarah glyphs are the same size as the others on the widget and notification,
  and the Tanya flame sits closer to its menorah.

## 1.25 (version code 32)

### Added
- The reader's navigator has its own layouts for the **Haftarah** (the Prophets: pick Early, Later
  or the Twelve, then a book and a chapter) and for **Tanya** (pick one of its five parts, then a
  chapter), instead of showing the Tehillim dial. Inside Chitas the book button follows the part
  you are on; picking a place there opens the ordinary reader at it, with a **‹ Chitas** button to
  return to the day's three parts.
- **Tanya scrolls on**: past the end of a chapter the next one loads, continuing from one part
  into the next (and back at the top), like the Torah and Tehillim.

### Changed
- Loading the next or previous chapter by scrolling is **less sensitive**. It now takes a
  deliberate pull of about half an inch against the end of the text, once per touch, instead of
  any small drag or a fling that merely reached the end.

## 1.24 (version code 31)

### Added
- **Month-calendar widget**, a second home-screen widget. It shows the Hebrew or Gregorian month
  with both dates in every cell, pages with ‹ › and Today without opening the app, and a tap on
  the heading raises the date navigator to jump to any year and month. A small עב / EN toggle
  switches calendar. Tapping a day opens that day's sheet in the app.
- The date widget now shows the **candle-lighting and Havdalah** line the notification does, when
  it is relevant.
- The widget's Tehillim, parsha and Chitas buttons carry the harp, scroll and menorah glyphs.

### Changed
- The **Chitas reader** is now a three-part toggle at the top (Chumash, Tehillim, Tanya) showing
  one part at a time. Scrolling past the end of a part loads the next chapter, and past the top
  the previous one, so there are no neighbouring-section scroll zones to hit. The Tehillim/Torah
  switch is hidden there.
- The Tanya part shows the **whole day's lesson**, not only where it starts.
- Notification buttons for Tehillim, the parsha and Chitas now use the width available, in a
  slightly smaller type, and shorten the middle of a long label so the verse range stays visible.
- The scripture navigator is calmer, in the app's own gold and glass styling, and the five books
  of the Chumash fit the screen width.

## 1.23 (version code 30)

### Added
- The day sheet's scriptures section ends with a **Chitas** link when the setting is on,
  opening that day's Chumash, Tehillim and Tanya. It follows the day being viewed rather than
  today, so browsing to another date shows that date's portions.

## 1.22 (version code 29)

### Added
- **Daily Chitas** (חת״ת), the Chabad daily study cycle. A button on the widget and the
  notification opens the day's Chumash aliyah, Tehillim and Tanya as three foldable sections in
  one reader view. It is off by default and lives with the other reader buttons in Settings, so
  it is available whichever custom you follow. The portions follow the Hebrew day and move on at
  nightfall, and they are downloaded ahead of time like the other readings.
- The widget and the reader can now be given **different background transparencies**; linking
  them stays the default.

### Changed
- Candle lighting and Havdalah handle Yom Tov that falls on or beside Shabbat more accurately:
  lighting waits until nightfall when the eve is itself Shabbat or Yom Tov, and there is no
  Havdalah when Yom Tov follows.
- Prayer instructions are styled apart from the prayer text rather than running into it.
- Zmanim rows have a proper right-to-left layout in Hebrew.
- The date now refreshes from the zman alarms rather than a separate midnight job.

### Credits
- Tanya text from Kehot Publication Society (CC BY-NC 4.0, kehot.com), via Sefaria.

## 1.21 (version code 28)

### Added
- **Chabad custom.** Chabad (Nusach Ari) is now offered alongside Ashkenaz, Sefard and Edot
  HaMizrach, following Siddur Torah Or: the weekday services, Kiddush Levana and Bedtime Shema
  from Sefaria, and Friday Mincha, Kabbalat Shabbat and Shabbat Maariv from Hebrew Wikisource.
  Shabbat-day services, Havdalah and candle lighting use Nusach Sefard, as Torah Or online has
  none. Its long sections are split into the same parts as the other customs.
- **About** section at the bottom of Settings: the version, what's new in it, and links to the
  source code and full changelog.
- The first-run setup also offers **Do Not Disturb** access, so the date and zmanim stay visible
  in Do Not Disturb and Bedtime mode.

### Changed
- Prayers show one paragraph per line instead of running together.
- The custom setting is a short list, since four choices no longer fit in one row.

## 1.20 (version code 27)

### Changed
- **Prayers fold by section.** A prayer opens with each part of the service folded to a
  heading; tap a heading to open or close it. Siddur Ashkenaz's many small sections are merged
  into the service's main parts (for example Pesukei Dezimra, Shema and its blessings, Amidah).
- **Birchot HaShachar** runs from Modeh Ani through Birkat Kohanim in every custom, and
  Shacharit begins right after it (with Eilu Devarim for Ashkenaz and Sefard).
- Weekday Arvit no longer repeats Birkat HaLevana and Kriat Shema al HaMita, which have their
  own buttons.

### Added
- **Prayers work offline.** Each prayer is kept on the phone after its first download, and the
  background download also fetches the prayers for your custom.

## 1.19 (version code 26)

### Added
- **Siddur at prayer times.** While a prayer's time is open, the notification shows a button
  that opens it from the chosen custom's siddur on Sefaria: Birchot HaShachar (dawn to sof zman
  Shema), Shacharit (dawn to chatzot), Mincha (mincha gedola to nightfall), candle lighting (an
  hour either side), Havdalah (three hours from Havdalah on Motzei Shabbat), Arvit (plag to
  dawn; Shabbat services on Shabbat) and Kriat Shema al HaMita (nightfall to dawn). One setting
  turns them on, with a checklist of which to show.

### Changed
- **Candle lighting** shows two candles, and the notification's candle-lighting and Havdalah
  times follow the 12/24-hour setting.
- **Settings** option pills no longer wrap into uneven heights; a few labels are shorter.

### Fixed
- In Hebrew, a time such as "6:12 PM" no longer displays as "PM 6:12".
- Siddur texts whose Sefaria title does not start with "Siddur" now load with their Hebrew.

## 1.18 (version code 25)

### Added
- **Date navigator.** Tap the month/year heading in the calendar to jump anywhere: a
  Hebrew/Gregorian toggle, a year that steps, scrubs while held, or can be typed, and a
  tappable month grid (Adar I/II in leap years). A Today shortcut returns home.
- **Custom (Nusach) setting.** Ashkenaz, Sefard, or Edot HaMizrach; the app's prayer texts
  come from that custom's siddur on Sefaria.
- **Aleinu.** The Birkat HaLevana reader now continues through Aleinu (per the chosen
  custom) instead of ending with an instruction to say it.
- **Settings backup.** A Backup section in Settings saves every setting to a JSON file and
  restores from one; each value keeps its exact type and foreign files are rejected.
- **Tap a verse to translate.** In the reader, tapping a verse flips just that verse between
  Hebrew and English; tapping again flips it back.

### Fixed
- **Hebrew/Gregorian toggle.** Toggling the calendar now lands on the month being viewed
  (or the day just tapped), not wherever the other calendar last was.

### Internal
- Swallowed errors in the notification service are now logged; dead code removed; the
  calendar month-anchor conversion is unit-tested.

## 1.17 (version code 24)

### Added
- **First-run setup.** A new install opens with a short checklist that asks for notifications
  and approximate location, each with its own Allow button. Allowing location saves the nearest
  city straight away, so zmanim, the sun arc and the compass work without a trip to Settings.

### Changed
- **Sun arc.** The sun now rises at the right (east) end of the arc and sets at the left (west).
  The path it has travelled is drawn bright, an arrowhead shows where it is heading, the ends are
  labelled with the sunrise and sunset times, and a countdown shows the time left until sunset.
  Today's arc stays current while it is open; other days show that day's sunrise, sunset and
  sha'ah length.
- **Moon.** The moon is drawn in its current phase. Its phase and illumination now come from the
  moon's age, counted from a known new moon, instead of the day of the Hebrew month, which could
  be off by about 10 percentage points.

### Fixed
- **Jerusalem compass.** It now corrects for magnetic declination, so the direction is measured
  from true north (it was off by about 10° in parts of North America). It also no longer jitters,
  spins the long way round, or flashes on and off at the edge of alignment.

## 1.16 (version code 23)

### Fixed
- **Birkat HaLevana.** Tapping the Birkat HaLevana badge on the day sheet opened an empty reader
  with a "No internet connection" message. It now opens the blessing, shown as plain paragraphs
  in Hebrew or English.

## 1.15 (version code 22)

Everything since 1.12. Versions 1.13 and 1.14 were development builds and were never published.

### Added
- **Calendar screen.** The app now opens into a translucent month grid that can be browsed by
  Hebrew or Gregorian month, with both dates in every cell, dots for holidays, fasts, and Rosh
  Chodesh, and a "Today" button. Tapping a day opens a sheet with its holidays, zmanim, and links
  that open the parsha, haftarah, and daily Tehillim in the reader. Settings moved behind the gear icon.
- **Shabbat and Yom Tov.** Candle-lighting time with a live countdown on Friday and Erev Yom Tov
  (18, 20, 30, or 40 minutes before sunset), Havdalah by a chosen opinion (8.5°, 42, 50, or 72
  minutes), and a Shabbat Shalom banner on the lockscreen. Candle lighting, Havdalah, and
  Havdalah (Rabbeinu Tam) can also be selected in the zmanim list.
- **Sun, moon, and direction.** A sun-arc view of the day with the current sha'ah zmanit, moon
  phase and illumination, the Birkat HaLevana window with its text, and a Jerusalem compass
  showing direction and distance.
- **Reader.** A Tehillim/Torah switch, continuous scrolling that loads the next or previous
  chapter (across Torah books), the haftarah of the week (with a chooser when there are
  several), a banner showing the week's parsha and haftarah references, and a navigation dial
  for jumping to any Tehillim chapter, Torah chapter, or parsha.
- **Offline downloads.** Upcoming Tehillim (1 week by default) and parsha readings (3 weeks by
  default) are fetched in the background, on Wi-Fi only unless mobile data is allowed.
- **Fast times.** Fast days show their start and end: minor fasts from alot hashachar to tzeit
  hakochavim, major fasts from the previous sunset to tzeit hakochavim.
- **Widget transparency.** The widget background opacity is adjustable from 10% to 100%.
- New launcher icon with themed-icon (monochrome) support.

### Changed
- English text now uses Sefaria's contemporary JPS Tanakh (2023) instead of the 1917 translation;
  footnote markers are removed.
- Chapter and verse labels take the colour of their source: amber for Torah and Tehillim, mint
  for haftarah.
- The navigation overlay reads right to left in Hebrew, and the Tehillim dial turns about 2.5
  times faster.
- Widget text is right-aligned.
- Tapping the widget or the notification opens the calendar instead of Settings.

### Fixed
- Widget showed "Can't load widget" on OnePlus/OxygenOS launchers.
- The expanded notification cut off the last zmanim; they now use a two-column grid.
- In aliyot view, verses fetched by scrolling past a mid-chapter boundary were not shown.
- Tapping the widget could stack two calendar overlays.

### Release engineering
- Releases are now built in release mode and signed with the release key, so F-Droid can verify
  them. The 1.12 GitHub asset was a debug build, which is why F-Droid stayed on 1.3.

## 1.12 (version code 19) — 2026-09-01

- Built-in Sefaria text reader: daily Tehillim and weekly parsha buttons on the widget and
  notification, right-to-left flowing text, pinch zoom, nikkud and te'amim toggles, Hebrew numerals.
- Tikkun mode: STaM script in the authentic Torah-scroll line layout (tikkun.io data).
- Parsha by chapters or aliyot; petucha/setuma scroll spacing option.
- Customary Elul Tehillim, three additional daily chapters through Yom Kippur.
- Texts are cached for offline rereading.

## 1.3 (version code 4) — 2026-06-17

- Last version published on F-Droid before 1.15.

## 1.2 (version code 3) — 2026-05-24

## 1.1 (version code 2) — 2026-04-27

## 1.0 (version code 1) — 2026-04-27

- Initial release: Hebrew date on the lockscreen and home-screen widget, Jewish holidays,
  Shabbat, parsha, Omer count, zmanim via KosherJava, Diaspora and Israel modes, Hebrew and
  English display languages.
