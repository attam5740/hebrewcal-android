# Learning picks, Daf Yomi, personal dates, Chanukah candles: design

2026-11-27 · approved approaches recorded below · no release until the user asks (and no F-Droid push until explicitly requested)

## Intent

Hebrew Calendar serves the Orthodox community: at a glance, without opening anything, it says what today is and what it asks of you. Two gaps:

1. **The daily learning is organised around one custom.** Tehillim and the parsha are buttons; Chitas (Chabad) bundles Chumash + Tehillim + Tanya under its own switch; the haftarah is only a banner link; Daf Yomi, the most widely followed daily cycle, is missing. The user wants one uniform model: a person picks *which* daily/weekly learning they follow, and the whole app (reader, notification, widget, day sheet) arranges itself around those picks.
2. **The personal layer of the Hebrew calendar is missing.** Yahrzeits, Hebrew birthdays (bar/bat mitzvah), and wedding anniversaries recur by the Hebrew date, which Gregorian calendars cannot do.

Plus a small touch: show the Chanukah candle count.

These are three independent pieces, built in this order: **(1) learning picks + Daf Yomi**, **(2) personal dates**, **(3) Chanukah**.

## Goals

- Five learning picks, any subset (0–5): **Daily Tehilim, Weekly Portion, Weekly Haftarah, Daily Tanya, Daf Yomi**.
- A reader whose top bar is a toggle with one segment per pick, each segment today's portion, each scrolling on into the previous/next section with the pull behaviour the user approved (72dp bottom / 160dp top).
- Daf Yomi from Sefaria, amud by amud, continuing across masechtot.
- Personal dates entered in Gregorian or Hebrew, recurring on the Hebrew date, shown on the calendar surfaces, with optional advance reminders per date.
- Chanukah day shown with 🕯️ and the day number.

## Non-goals

- No commentaries (Rashi, Tosafot) in the Daf reader; Gemara text with the English translation only.
- No haftarah-by-custom table (Sefaria's calendar only gives this week's haftarah; customs differ). The Prophets navigator stays for browsing.
- No sync/cloud for personal dates; backup/restore through the existing settings file only.
- No exact-time reminders (no exact-alarm permission).

## Anti-goals (failure even if it "works")

- Anything a current Chitas user loses on upgrade (their three parts must still be one tap away).
- Scrolling that becomes finicky again: the retired Chitas leg mechanism must not return in another form.
- Wrong Hebrew dates for personal events (after-sunset births/deaths, Adar in leap years, short Cheshvan/Kislev): an off-by-one yahrzeit is worse than none.
- A notification that clips or drops a pick silently.

## Constraints

- Android/Kotlin/Compose app; widgets in Glance 1.0 (10-child container limit; `cornerRadius()` breaks on OxygenOS, use shape drawables); notification in RemoteViews.
- Builds must stay byte-reproducible for F-Droid. Release only when the user says; F-Droid only when explicitly requested.
- Sefaria texts: Daf from **William Davidson Edition** (Hebrew: "William Davidson Edition - Vocalized Aramaic", English: "William Davidson Edition - English"), licence **CC-BY-NC**, which needs a credit line like the existing Kehot Tanya credit. Pin both versions in `SefariaRefs.textUrl` as Tanya is pinned.
- Verified Sefaria behaviour (2026-11-27):
  - `/api/calendars?year&month&day` item **"Daf Yomi"** → `ref` e.g. `"Arakhin 10"`, `displayValue.he` `"ערכין י׳"`.
  - `/api/texts/Arakhin 10` returns both amudim nested (`sections ["10a"]`, 2 arrays), `next "Arakhin 11a"`, `prev "Arakhin 9b"`.
  - A single amud (`"Arakhin 2a"`) returns a flat array; `next`/`prev` are amud-granular (`2a → 2b`).
  - At a masechet's edges `next`/`prev` are **null** (`Arakhin 34a next null`, `Bava Kamma 2a prev null`).
  - **Not every Daf Yomi day is a Bavli daf.** The calendar gives Mishnah refs for the Mishnah-only tractates (`2027-03-13: "Mishnah Kinnim 2:1-3:1"`, `2027-03-24: "Mishnah Middot 1:1-2:2"`), sometimes **two items on one day** (`2027-03-12: "Meilah 22a"` + `"Mishnah Kinnim 1:1-4"`; `2027-03-15: "Mishnah Kinnim 3:5-6"` + `"Tamid 25b"`). `Kinnim`, `Middot`, `Shekalim` do not exist as Bavli titles on Sefaria (`"Could not find title"`); Shekalim in the Daf Yomi is the Yerushalmi (`"Jerusalem Talmud Shekalim 1:1"`, Guggenheimer, CC-BY). Mishnah texts default to Torat Emet (Hebrew, public domain) + Kulp Mishnah Yomit (English, CC-BY).

## Approaches (decided)

### Reader structure — picked: **A, one reader, one segment per mode**

- **A (picked).** Each segment is today's portion opened in the ordinary reader (modes `tehillim`, `parsha`, `haftarah`, `tanya`, new `daf`), reusing `ReaderWindow` + `EdgePull` scrolling, `TikkunScrollBody`, aliyot partitioning and the Elul supplement. Switching segments keeps each segment's place. The Chitas leg machinery (`LegWindow`, `LegRows`, `LegTriggerEffect`, the Chitas nested-scroll direction tracking, the up-extension compensation) is retired.
  Why: one scrolling path, which the user just validated on the device; every display option already works per mode; removes the code that was finicky.
- B (rejected). Grow the Chitas multi-leg reader to five parts: would need tikkun, Elul and aliyot rebuilt inside legs, and keeps the finicky trigger code.

### Personal-date storage — picked: **A, a list in the existing preferences**

- A (picked). Serialized list (JSON) in DataStore next to other prefs; included in `SettingsBackup` export/import. Tens of entries at most.
- B (rejected). Room table: overkill; backup needs separate work.

### Advance reminders — picked: **A, checked at the existing daily refresh**

- A (picked, confirmed by the user after review). The midnight/date-change refresh that already redraws the notification also posts any personal-date reminder whose lead time lands today, on its own notification channel ("Personal dates", default importance; the user can silence it in Android settings). Reminders arrive around midnight.
- B (rejected). Exact alarm per reminder at a chosen hour. Review found the app already declares `SCHEDULE_EXACT_ALARM`/`USE_EXACT_ALARM` and uses `setExactAndAllowWhileIdle` for zmanim, so cost was not the obstacle; the user still chose midnight.
- The reminder's visibility runs from the lead-time day to the occasion (see Part 2), not just one alert.
- Lead time counts **civil days before the Gregorian day whose daytime carries the occasion's Hebrew date**; posted by the first refresh on or after civil midnight of that day; each entry's reminder is posted at most once per occurrence (dedupe across repeated refreshes).

## Part 1 — Learning picks and Daf Yomi

### Settings

- Replace `showTehillimButton`, `showParshaButton`, `chitasButtonOn` with five booleans: `learnTehillim`, `learnParsha`, `learnHaftarah`, `learnTanya`, `learnDaf` (names are the builder's).
- **Migration (one-time):** `learnTehillim = showTehillimButton || chitasButtonOn`; `learnParsha = showParshaButton || chitasButtonOn`; `learnTanya = chitasButtonOn`; `learnHaftarah = false`; `learnDaf = false`. Old keys then ignored. `SettingsBackup` import accepts old files the same way.
- `showElulTehillim` stays (applies to the Tehilim segment).
- Settings shows the five as a checklist, each row with its glyph and label, in the order above.
- Order of segments everywhere = the order above (Tehilim, Portion, Haftarah, Tanya, Daf), laid out right-to-left in Hebrew.

### Glyphs (user-chosen)

All drawn in the existing line style, ~24dp, tinted (white in the reader toggle, gold on the widget/notification). Compose `Canvas` versions for the reader and settings; vector drawables for widget and notification (`ic_glyph_*`).

- Tehilim: existing harp. Portion: existing two-roller Torah scroll. Tanya: existing Chabad menorah.
- **Haftarah — H1:** a single-roller scroll (one roller with handles, sheet unrolled to the right with a curled free edge, three text lines).
- **Daf Yomi — D2:** the Talmud page: a solid rounded block at top centre (the opening word), three thick Gemara lines beneath it in the centre column, fine closely spaced lines (Rashi / Tosafot) filling both margin columns, and the margins wrapping beneath the Gemara as full-width fine lines.
  Reference rendering: `/tmp/hebrewcal-test/daf/mk2.py` functions `haf_h1`, `daf_d2` (geometry in units of `u`, centre-relative). Copy the geometry into `res/drawable` vectors and Compose draw functions.

### Reader

- **Top toggle:** generalise `ChitasToggle` into a `LearningToggle` with one segment per enabled pick (0–5), glyph + label, same gold active styling. With 0 picks, no toggle (the reader still opens whatever was asked, e.g. from the navigator or day sheet). With 5 picks, labels shrink (as the current toggle does) and drop to glyph-only only if they still do not fit.
- **Segment content (today, nightfall-advanced like Chitas today):**
  - Tehilim: today's day-of-month portion (+ Elul supplement when on).
  - Portion: the **whole week's parsha**, partitioned by aliyot, each aliyah a **tappable heading that folds/unfolds** (as prayer sections do). On open, **today's aliyah is unfolded and scrolled to**, the others folded (Sunday = Rishon … Shabbat = Shevi'i, the existing `ChitasSchedule` mapping). Aliyot toggle and tikkun still apply (tikkun shows the whole range in scroll layout; folding does not apply in tikkun).
  - Haftarah: this week's haftarah (first of `ParshaRef.haftarot`; when several, the existing chooser).
  - Tanya: today's whole Tanya Yomi lesson (existing range logic from `ChitasSchedule.tanyaLegRef`), then continuing chapter by chapter via the existing Tanya `ReaderWindow` support.
  - Daf: **today's Daf Yomi calendar item(s), used verbatim**, in order (two items on a transition day, each with its own header). Bavli refs use the pinned Davidson versions; Mishnah and Yerushalmi refs use Sefaria's defaults (credit lines for each licence shown).
- **Switching segments** keeps each segment's loaded window and scroll position for the life of the reader (ViewModel-held per segment). Leaving and re-entering a segment restores it; the day changing (nightfall) resets to the new day's portions on next open.
- **Scrolling on:** all segments use `EdgePull` (72dp bottom, 160dp top) and `ReaderWindows`. For Daf, the window advances by **amud** using `next`/`prev` from the response; when they are null (masechet edge) it continues into the next/previous masechet in the Daf Yomi order: a bundled list of the cycle's units in order, each either a Bavli tractate (first amud, usually `2a`; last amud) or a Mishnah-only/Yerushalmi stand-in (`Mishnah Kinnim`, `Mishnah Middot`, `Jerusalem Talmud Shekalim`) continued by chapter/mishnah via their own `next`/`prev`. The builder derives first/last amud from Sefaria's index and verifies the list against the calendar. Mapping amudim onto the window's integer chapter numbers is the builder's choice.
- **Headers:** Daf sections headed by amud ("ערכין י׳ ע״א" / "Arakhin 10a"); masechet name included once the window spans two masechtot.
- **Display options per segment** (hidden where they do not apply):
  - Language EN/עב: all.
  - Nikkud: Tehilim, Portion, Haftarah, **Daf** (the Davidson Aramaic is vocalized).
  - Te'amim: Tehilim, Portion, Haftarah.
  - Tikkun: Portion only. Aliyot partition toggle: Portion only.
  - Tap-a-verse to flip language: all.
- **Navigator (book button)** follows the active segment: Torah navigator for Portion, Tehillim dial, Prophets navigator for Haftarah, Tanya navigator, and a new **Talmud navigator** for Daf (masechet chips grouped by seder, then a daf dial over that masechet's range; picks open that daf). Picking a place replaces that segment's content (no separate "‹ Chitas" back button any more; the segment's today-portion is restored by tapping its segment again — builder may add a small "today" affordance if needed).
- **Changing picks from the reader:** the reader's settings (⚙) row gains the five glyphs with labels; tapping one toggles that pick (**on = bright gold, off = dimmed gold**). The toggle bar updates immediately. This writes the same preferences as Settings (one source of truth).
- **Removed:** `ModeToggle` (Tehillim⇄Torah switch) and the `WeekBanner` haftarah/parsha link strip are superseded by the toggle; the reader keeps no separate Chitas mode (`mode = "chitas"` intents from old widgets/notifications open the learning reader on its first segment).

### Notification (RemoteViews)

- Replace the pill buttons with **items: glyph + today's reference** (e.g. harp ס״ט–ע״א, scroll וישלח · שני, H1 עובדיה, menorah ליקוטי אמרים ה, D2 ערכין י׳), in the picks order, right-to-left in Hebrew. Each item taps through to the reader **on that segment**.
- Colours: keep the current per-item text colours (amber for Tehilim/Tanya/Daf, mint for Portion/Haftarah, as the pills had).
- **Overflow (user-decided after review): nothing is ever dropped.**
  - Collapsed view (fits one row under the date): every pick present; references shortened with `PillLabelFit` first, and items whose text still does not fit become **glyph-only** (still tappable).
  - Expanded view: glyph + text, **wrapping to a second row** as needed.
- Portion item shows parsha + today's aliyah name.

### Widget and day sheet

- Date widget: its reader buttons follow the picks, each opening its segment. **When the widget is small, a single row of glyphs only; when there is room, glyph + label rows** (as `PillRow` now). No pick is dropped silently (today the third pill disappears at the default size). Use Glance size modes (`SizeMode.Responsive`/`Exact`) to choose; watch the 10-child limit.
- Day sheet: its reading rows follow the picks for today, but **for any browsed day** shows all five rows (so browsing stays useful whatever the picks), each opening that day's portion.

### Prefetch

- `TextPrefetchJob` fetches the upcoming portions of every enabled pick, including the Daf (today's and tomorrow's daf), on the same network policy as now.

## Part 2 — Personal dates

### Entry model

- Fields: **name** (free text), **occasion** (Yahrzeit / Birthday / Wedding), for Birthday a **girl/boy** choice (optional; needed only for bat/bar mitzvah), the **date** entered as Gregorian or Hebrew, and per-date **reminder lead time** (none / same day / 1 day / 3 days / 1 week / 2 weeks / 30 days; builder may adjust the list), and an optional note.
- Gregorian entry has an **"after sunset"** checkbox; when set, the Hebrew date is the next day's. Conversion via KosherJava; only the **Hebrew date (day, month, year)** is stored (plus the original Gregorian for display).
- Stored list is part of `SettingsBackup`.

### Recurrence rules (Hebrew calendar)

- Annual on the stored Hebrew day/month.
- **Adar:** an event in Adar I or Adar II of a leap year keeps that month in later leap years. An event in plain-year Adar falls in **Adar II for birthdays/bar-bat mitzvah/weddings** and **Adar I for yahrzeits** in leap years (common custom; builder exposes a per-entry override only if cheap).
- **30 Cheshvan / 30 Kislev** in a year where the month has 29 days → **the 29th** (common practice; documented as a rule, not configurable).
- **Bat mitzvah:** girl's Hebrew birthday at age 12; **bar mitzvah:** boy's at age 13. Shown as a special label in that year only.
- Yahrzeit: from the first anniversary on (the first-year burial-date custom is out of scope).
- Ages/years: "Nth yahrzeit", "turns N", "Nth anniversary" where sensible.

### Where it shows

- **Calendar month grid and month widget:** a small mark on days with a personal date (distinct from holiday marks; builder chooses colour within the existing palette).
- **Day sheet:** a "Personal dates" section listing that day's entries.
- **Persistent notification:** on the day, a line ("Yahrzeit: Avraham ben Yitzchak · 12th" / "Sarah's Hebrew birthday" / "Bar mitzvah: …"). A yahrzeit also shows **from the evening before at nightfall** ("Yahrzeit begins tonight — light a candle"), using the existing nightfall-advanced date.
- **Advance reminder (user-decided 2026-11-27):** from the day the lead time arrives **until the occasion's date**, the reminder stays visible as a line in the **persistent notification** and on the **date widget** ("Yahrzeit of Avraham ben Yitzchak in 5 days — ט״ו אדר"), each with a **silence button** (🔕). Silencing hides that reminder for **this occurrence only** (it returns next year); it does not hide the on-the-day line itself. Silenced state is stored per entry and occurrence year, and survives restarts and backup/restore. When the lead time first arrives, the midnight refresh also posts one alert on the "Personal dates" channel so the reminder is noticed; that alert carries the same silence action. Tapping a reminder opens the day sheet for that date. Several reminders at once are listed in date order (expanded notification) or collapsed to a count ("3 upcoming dates") where space is tight.

### Management UI

- Settings → **Personal dates** screen (same card/toggle styling as Settings): list sorted by next occurrence with name, occasion icon/emoji, Hebrew date and "in N days"; **+ Add**; tap to edit; swipe or button to delete with confirmation.
- Editor: name, occasion segmented choice, girl/boy (birthday only), date-type switch (Gregorian ⇄ Hebrew), the date picker for that type (Hebrew picker: day, month incl. Adar I/II in leap years, year), "after sunset" (Gregorian only), reminder lead time, note. Shows the resulting Hebrew date live ("→ ט״ו אדר תשמ״ה") before saving.
- Day sheet gets an "Add a personal date on this day" link that opens the editor pre-filled with that Hebrew date.

## Part 3 — Chanukah candles

- Wherever "Chanukah" is shown with its day (notification title line, widget, day sheet, calendar cell labels), append **🕯️** with the day number, e.g. "חנוכה 🕯️3" / "Chanukah 🕯️3". (There is no per-count candle emoji; 🕎 shows all eight branches.) Fix the Hebrew label to carry the day for all eight days (today only day 1 is labelled).

## Left to the builder

- Data shapes, preference key names, migration code placement.
- The amud ↔ integer mapping for the Daf window, and the bundled tractate order list format.
- Talmud navigator layout details within the existing navigator style.
- Exact colour for personal-date marks; reminder lead-time list.
- Splitting into tasks/commits; tests for: migration, picks ordering, Daf window across masechet boundaries, Gregorian→Hebrew with after-sunset, Adar and 30-Cheshvan/Kislev rules, bar/bat mitzvah year, reminder-day computation, Chanukah label.

## Calls made without the user (check these)

1. Day sheet shows all five reading rows for browsed days regardless of picks (today's rows follow the picks).
2. Old Chitas users migrate to Tehilim + Portion + Tanya on; Haftarah and Daf start off for everyone.
3. Nikkud toggle kept for the Daf (vocalized text); te'amim/tikkun hidden there.
4. Adar default: Adar II for birthdays/weddings, Adar I for yahrzeits; 30 Cheshvan/Kislev falls back to the 29th.
5. Reminders arrive at the midnight refresh, on their own silenceable channel.
6. Picking a place from the navigator replaces that segment's content; the "‹ Chitas" back button goes away.
7. Mark yahrzeit from the first anniversary only (no first-year burial-date rule).
8. Silencing a reminder hides the advance reminder for this occurrence only; the on-the-day line still shows, and the reminder returns next year. A one-time alert is also posted when the reminder period starts.
