# Special-day readings, siddur at the table, shareable Shabbat card: design

2026-11-28 · the user chose these three from a review of the code base and said "go with your picks" · three independent pieces, built in this order: **(1) special-day readings**, **(2) siddur texts beyond the prayer windows**, **(3) shareable Shabbat card** · no release until the user asks

## Intent

Hebrew Calendar serves the Orthodox community: without opening anything it says what today is and what it asks of you, and the reader gives the day's texts. Three gaps after 1.26:

1. **Only the weekly parsha is a reading.** Rosh Chodesh, Chanukah, fast days, Purim, every weekday Yom Tov and the five Megillot have no entry anywhere. Sefaria's calendar feed, which the Parsha and Haftarah picks read from, only knows Shabbat: on a weekday special day it repeats the coming Shabbat's portion (checked 2026-11-28: Rosh Chodesh Tevet, a Chanukah Friday, Purim, 10 Tevet and Pesach day 1 all came back as the week's parsha). Shabbat special readings (Shabbat Chanukah, Shabbat Chol HaMoed, the four parshiyot's maftir and haftarah) do come through the feed correctly.
2. **The siddur is only there at prayer time.** The prayer buttons appear while a prayer's window is open. The texts most needed from a phone have no window: Birkat Hamazon after a meal, Kiddush, the blessings after a snack, Tefilat HaDerech, Sheva Brachot.
3. **Nothing to pass on.** Each week someone sends the shul's WhatsApp group the candle-lighting and Havdalah times. The app has every number but no way to share them. The idea was developed in `brainstorm/ideas-log.md` (entry 10, with a mockup at `brainstorm/mockups/shabbat-share-card.mockup.html`); this design follows it with the scope cuts noted below.

## Goals

- On a day with its own Torah reading, the app shows it in the day sheet, in the notification and widget (as the Parsha item's label that day), and opens it first in the reader's Parsha segment, with the Megillah where the day has one.
- Yom Tov in full, Diaspora and Israel: every day of Pesach, Shavuot, Rosh Hashanah, Yom Kippur, Sukkot, Shemini Atzeret, Simchat Torah, plus Rosh Chodesh, Chanukah (eight days, including Rosh Chodesh Tevet inside Chanukah), the fasts, Purim, and the Megillot on their days.
- A Siddur section on the day sheet with Birkat Hamazon, the after-blessings, Kiddush, Tefilat HaDerech and Sheva Brachot in the user's nusach, readable offline once fetched, plus a Kiddush button in the notification while Kiddush is said.
- One tap from the day sheet makes a card (image, text, or both) of the coming Shabbat's times for the user's city, in the app's language, with optional shul times, shared through Android's share sheet or printed.

## Non-goals

- Minchah readings on fast days and Yom Kippur (Jonah) and the Shabbat Minchah reading: morning readings only, plus the Megillot. The navigator reaches everything else.
- Haftarah by community custom in general: the table carries only the Yom Tov and fast-day haftarot it introduces, with a Sephardi alternative where the two customs differ for those days; the alternative is used for Edot HaMizrach only (Sefard and Chabad read the Ashkenazi haftarot here; Chabad's own few variants are out of scope). Shabbat haftarot keep coming from Sefaria.
- Automatic Shabbat/Yom Tov insertions in Birkat Hamazon (Retzei, Ya'aleh VeYavo): the siddur text shows them with its own instructions, as the prayer reader does today.
- A "Share times" action on the notification: Android allows three actions and the prayer buttons use them. The card starts from the day sheet.
- A bilingual card: one language per card, the app's language by default, switchable on the share sheet.
- Hebrew city names beyond the 109 cities in the built-in list.

## Anti-goals (failure even if it "works")

- A wrong reading on a holy day. An off-by-one in the Chol HaMoed sequence or a Diaspora reading shown in Israel is worse than showing the parsha. Every table row is checked against a published luach in a unit test for a known year.
- Losing the weekly parsha: on a special day it must stay one tap away in the reader and on its row in the day sheet.
- Siddur texts that open only online. These are read at a table, often on Shabbat: they must be fetched ahead.
- A card with a wrong time. The card uses the same numbers the day sheet shows, with the basis (candle offset, Havdalah opinion) printed on it.
- Anything that breaks the notification layout or the Glance widget's child budget.

## Constraints

- Android/Kotlin/Compose; Glance 1.0 widgets (10 children per container); RemoteViews notification with at most three actions.
- KosherJava 2.4.0 supplies the day: `yomTovIndex`, `isRoshChodesh`, `dayOfChanukah`, `isTaanis`, `isCholHamoed`, `getParshah`, `getSpecialShabbos`, `isShabbosMevorchim`, `getMolad`, with `inIsrael` from the location setting.
- Sefaria texts as today: Tanakh from the Masorah edition (nikkud and te'amim; the Megillot are in the `TANAKH_BOOKS` set, so the commentary long-press works on them), siddur sections by their index paths (`Tefillot.kt`), cached under `files/sefaria`.
- The reader shows one book window at a time (`ReaderWindow`): a special reading from Numbers cannot sit in the same window as the week's parsha from Genesis.
- The nightfall-advanced date the picks already use is the day a reading belongs to; Megillat Esther belongs to Purim from its night.
- Reproducible F-Droid build; no new native dependencies.

## Approaches (decided)

### Where the special reading lives in the reader — picked: **B, the Parsha segment opens the day's reading; the parsha is one tap away**
- A. A sixth pick, "Today's reading": a segment of its own. Rejected: the toggle, notification and widget are built for five, and the segment would be empty most of the year.
- B. The Parsha segment opens the day's reading as its window, with a link row at the top ("This week: Vayechi ›") that swaps the segment to the weekly parsha, and a row for the Megillah where there is one. The notification and widget label that segment with the day's name. Picked: nothing new to fit anywhere, and the weekly parsha is still one tap away.
- C. Append the special reading as sections inside the parsha window. Rejected: one book per window; mixing books would break the scrolling continuation.

### Source of the special readings — picked: **A, a table in the app**
- A. A Kotlin table keyed off KosherJava's day flags, with Sefaria refs. Picked: works offline, deterministic, testable.
- B. Sefaria's calendar feed. Rejected: it does not carry weekday readings (checked above).
- C. Another feed (Hebcal). Rejected: a second network dependency for data that never changes.

### Siddur texts — picked: **A, from the four Sefaria siddurim the prayer buttons already use**
- A. Same sources, same reader. Picked. Chabad's Kiddush comes from Siddur Torah Or on Wikisource, which the app already reads for Chabad's Friday-night service; where a nusach's siddur lacks a text, fall back to the closest nusach and say so in a note, as candle lighting does today.
- B. Bundle the texts in the APK. Rejected: licensing and size; and the app's pattern is cache-first fetch.

### Card rendering — picked: **A, Canvas + StaticLayout to a Bitmap**
- A. Draw the PNG in code. Picked: full control of right-to-left layout, no WebView, works offline.
- B. Compose-to-bitmap. Rejected: needs a composition on screen and gives less control over the print size.

### Shul times — picked: **A, a small list in preferences**
- A. A JSON list in the existing preferences, in the backup file, edited in Settings. Picked: the same shape as personal dates.
- B. Free text on the card. Rejected: a rule ("Mincha = sunset − 10") must recalculate weekly or the card goes stale.

## Part 1 — Special-day readings

### The table

`data/SpecialReadings.kt`, pure Kotlin, unit-tested. `SpecialReadings.forDay(cal: JewishCalendar, nusach: Nusach): DayReadings?` returns null on an ordinary day, else:

```kotlin
data class SpecialReading(val ref: String, val aliyot: List<String>, val labelEn: String, val labelHe: String)
data class DayReadings(
    val nameEn: String, val nameHe: String,          // "Rosh Chodesh Tevet", "Chanukah 🕯️3", "Purim", "Pesach I"
    val torah: SpecialReading?,                       // the morning reading, aliyot as Sefaria refs for folding
    val maftir: SpecialReading?,                           // when there is one (Shabbat Rosh Chodesh, Yom Tov, Chanukah)
    val haftarah: SpecialReading?,                         // only where Sefaria's feed does not carry it (weekday Yom Tov, fasts)
    val megillah: SpecialReading?                          // Esther, Eicha, Shir HaShirim, Ruth, Kohelet
)
```

Coverage, with the sources the builder must take the refs from (a published luach: the standard Ashkenazi table as printed in the Koren or ArtScroll siddur; Sephardi haftarah differences from the same):

- **Rosh Chodesh** (weekday): Numbers 28:1-15 in four aliyot. On Shabbat: maftir Numbers 28:9-15 only (the feed carries the parsha and the haftarah "Hashamayim Kis'i"). Shabbat Erev Rosh Chodesh: nothing extra (haftarah Machar Chodesh comes from the feed).
- **Chanukah** days 1-8: Numbers 7 by day (day 1 Numbers 7:1-17; days 2-7 the day's nasi; day 8 Numbers 7:54-8:4), each in three aliyot; the Rosh Chodesh Tevet day(s) inside Chanukah: Rosh Chodesh reading with Chanukah as the fourth aliyah. Shabbat Chanukah: maftir only (the feed has the rest).
- **Fasts** (Gedaliah, 10 Tevet, Esther, 17 Tammuz): Exodus 32:11-14 and 34:1-10 in three aliyot, haftarah null (Minchah's is a non-goal). **Tisha B'Av**: Deuteronomy 4:25-40, haftarah Jeremiah 8:13-9:23, megillah Eicha (from the evening before).
- **Purim**: Exodus 17:8-16; megillah Esther from Purim night. Shushan Purim (Jerusalem) is a non-goal.
- **Pesach**: days 1 and 2 (Diaspora), Chol HaMoed by day with the Diaspora/Israel shift and the Shabbat Chol HaMoed exception (that Shabbat comes from the feed), day 7 and day 8 (Diaspora); maftir Numbers 28 on each; haftarot for the Yom Tov days (Joshua 5, II Kings 23, II Samuel 22, Isaiah 10:32-12:6); Shir HaShirim on Shabbat Chol HaMoed (or the last day when there is none).
- **Shavuot**: day 1 (Exodus 19-20, haftarah Ezekiel 1, maftir Numbers 28:26-31), day 2 Diaspora (Deuteronomy 15:19-16:17 or 14:22-16:17 on Shabbat, haftarah Habakkuk 2:20-3:19); Ruth on day 2 (Diaspora) or day 1 (Israel).
- **Rosh Hashanah**: day 1 (Genesis 21, maftir Numbers 29:1-6, haftarah I Samuel 1:1-2:10), day 2 (Genesis 22, haftarah Jeremiah 31:1-19).
- **Yom Kippur**: morning Leviticus 16, maftir Numbers 29:7-11, haftarah Isaiah 57:14-58:14.
- **Sukkot**: days 1 and 2 (Diaspora) Leviticus 22:26-23:44, maftir Numbers 29:12-16, haftarot Zechariah 14 and I Kings 8:2-21; Chol HaMoed by day (Numbers 29 in the Diaspora doubled pattern and the Israel pattern); Hoshana Rabba; Kohelet on Shabbat Chol HaMoed (or Shemini Atzeret when there is none).
- **Shemini Atzeret**: Deuteronomy 14:22-16:17, maftir Numbers 29:35-30:1, haftarah I Kings 8:54-66. **Simchat Torah**: Deuteronomy 33-34 then Genesis 1:1-2:3, maftir Numbers 29:35-30:1, haftarah Joshua 1. In Israel both fall on one day: the Simchat Torah reading.

The nightfall-advanced date is the day; `megillah` for Esther and Eicha is also returned on the evening before (the date advanced at nightfall already handles this: the builder confirms with a test that at 21:00 on Erev Purim the readings are Purim's).

Tests: `SpecialReadingsTest` walks a known year (5787, Diaspora and Israel) and asserts the reading for at least twenty dates against a luach the builder cites in the test file (Chanukah 1 and 8, Rosh Chodesh Tevet inside Chanukah, a Shabbat Rosh Chodesh, 10 Tevet, Purim, each Pesach day, Shabbat Chol HaMoed Pesach, Shavuot 1 and 2, Tisha B'Av, Rosh Hashanah 1, Yom Kippur, Sukkot 1, Hoshana Rabba, Shemini Atzeret, Simchat Torah), and that an ordinary Tuesday is null.

### Where it shows

- **Portion resolution** (`SegmentPortions.portion` for PORTION and HAFTARAH): on a day with `torah != null` the Parsha pick's portion is the day's reading (ref, aliyot, title = the day's name, `openAliyah` null so the first aliyah opens), carrying the weekly parsha as `weeklyAlternative` and the Megillah as `megillah`. On Shabbat with only a maftir, the parsha portion is unchanged and the maftir is appended as a last aliyah heading "Maftir". The Haftarah pick uses `haftarah` when the table has one, else the feed as today. The `SegmentPortion.Text` type gains the two optional fields.
- **Reader**: the Parsha segment opens the day's reading with aliyah headings folded except the first. Above the text, a link row "This week: Vayechi ›" (Hebrew: "השבוע: ויחי ›") swaps the segment to the weekly parsha through the existing `navigateTo`; and a row "Megillat Esther ›" when there is one, opening the Megillah in the same segment (mode "parsha", book from `TANAKH_BOOKS`, whole book as the window, commentary long-press on). Back from either returns to the day's reading (the segment keeps its stack of one).
- **Day sheet**: on a special day, a row "Today's reading · Rosh Chodesh" above the Parsha row (which keeps "Parsha · Miketz"), and "Megillah · Esther" when there is one. Both open the reader on that content.
- **Notification and widget**: the Parsha item's label is the day's name that day ("Rosh Chodesh", "Chanukah 🕯️3", "Purim", "Pesach I"); `LearningItemsFit.referenceFor` drops the aliyah suffix for a special reading. Nothing else changes.
- **Prefetch**: the special readings and Megillot of the next seven days are added to the parsha prefetch.

## Part 2 — Siddur at the table

### Texts and sources

A new `Tefillot.tableRefs(kind: TableText, nusach: Nusach): List<String>` for:

| Text | Ashkenaz | Sefard | Edot HaMizrach | Chabad |
|---|---|---|---|---|
| Birkat Hamazon | Berachot, Birkat HaMazon | Birchat HaMazon, Birchat HaMazon | Post Meal Blessing | Blessings, Birkat HaMazon |
| After-blessings (Me'ein Shalosh, Borei Nefashot) | Berachot, Birkat Hanehenin, Eating, Brachot Achronot | Blessings, Me'ein Shalosh (+ Birchat HaMazon, Blessing on Foods) | builder finds | builder finds; else Sefard |
| Kiddush, Friday night | Shabbat, Shabbat Evening, Kiddush | Shabbat Evening Meal, Shabbat Eve Kiddush | Shabbat Evening, Kiddush | Siddur Torah Or (Wikisource) heading for Kiddush; else Sefard |
| Kiddush, Shabbat day | Shabbat, Daytime Meal, Kiddusha Rabba | Shabbat Day Meal, Shabbat Day Kiddush | Daytime Meal, Kiddush | as above |
| Kiddush, Yom Tov (evening / day) | builder finds under Festivals | Holidays, Yom Tov Eve Kiddush / Yom Tov Daytime Kiddush | builder finds | as above |
| Tefilat HaDerech | Berachot, Tefillat HaDerech | builder finds under Various Blessings; else Ashkenaz | builder finds; else Ashkenaz | builder finds; else Ashkenaz |
| Sheva Brachot | builder finds; else Sefard | Various Blessings, Sheva Berachot | Assorted Blessings and Prayers, Sheva Berachot | Blessings, Sheva Berakhot |

The paths above were read from Sefaria's index on 2026-11-28; the builder verifies each (the `siddurSections` index walk) and records the verification date in `Tefillot.kt` as the existing functions do. A fallback to another nusach is shown as a one-line note under the heading ("Shown from Nusach Sefard"), the pattern candle lighting uses.

### Where it shows

- **Day sheet**: a "Siddur" section after the learning rows: rows in this order, each opening the prayer reader (mode "tefillah", sections folded, instructions grey): Kiddush (only on Shabbat and Yom Tov and their eves: evening Kiddush from candle lighting, day Kiddush from sunrise), Birkat Hamazon, After-blessings, Tefilat HaDerech, Sheva Brachot. The Megillah rows of Part 1 are not here; they belong to the readings.
- **Notification**: a `PrayerButton.KIDDUSH` with its own switch in Settings (on by default), windowed: evening Kiddush from candle lighting (or sunset on a Yom Tov second night) until three hours after nightfall; day Kiddush from sunrise + 3 h until Minchah Gedolah. Label "🍷 Kiddush" / "🍷 קידוש". Android shows at most three actions and today every active window becomes one in enum order, so Friday night (candle lighting, Arvit, Shema) would hide Kiddush. Add a small tested step, `PrayerWindows.shown(active)`, that keeps the three highest by this priority: candle lighting, Havdalah, Kiddush, Shacharit, Mincha, Arvit, Birchot HaShachar, Bedtime Shema. The Settings checklist keeps its order.
- **Offline**: the table texts of the user's nusach join the existing prefetch (cache-first, like prayers), so they open at the table without a connection; a nusach change refetches.

## Part 3 — Shareable Shabbat card

### Content

`ShabbatCard.build(...)` is a pure builder (unit-tested, both languages) from: the stretch of holy days the day sheet's date falls in or leads to, the city, `ShabbatTimes` per day, the user's selected zmanim, the shul times, and the options below. It produces a `Card` model and `ShabbatCardText.format(card)` the plain text (the shape in the ideas log: title line, dates, city, one block per eve, a day block, shul block, footer, "Shabbat Shalom!" or "Chag Sameach!").

**What one card covers**: the run of consecutive days on which work is forbidden that contains the chosen day (or the next such run), so a plain week gives Friday eve + Shabbat; Diaspora Shavuot on Thursday–Friday + Shabbat gives three eves and one Havdalah. The `Card` holds a list of eves (name, candle-lighting time, a "not before" note on a second night, sunset) and one Havdalah at the end; the morning zmanim are the first day's. The title is "Shabbat Parashat Noach", the Yom Tov name(s), or both joined with "·".

- Title as above; on a special Shabbat the parsha plus "· Shabbat Shekalim". Both dates in both calendars for the first eve and the last day.
- Each eve: candle lighting (bold) and sunset. Day: the selected morning zmanim (Sof Zman Shema and Tefillah as selected), Havdalah (bold) and Rabbeinu Tam when selected.
- Special weeks: a fast in the coming week (start and end from `FastSchedule`), Shabbat Mevarchim (the molad and the day(s) of Rosh Chodesh), and a clock-change line the week the zone's offset changes.
- Footer: "Candles 18 min before sunset · Havdalah at 8.5°" from the settings, and "via Hebrew Calendar" when the credit is on.

### Shul times

Settings → "Shul times": a list of lines, each with a label, a **day** (eve or day), and either a fixed time or a rule: an anchor (sunset, candle lighting, Havdalah, sunrise) ± minutes, taken from that line's day, rounded to the minute (the card may round to 5 as an option, default off). On a card with several eves, eve lines apply to the first eve; day lines to the day. Stored as a JSON string preference (`shul_times`, a list of objects with `label`, `day`, `time` or `anchor`+`minutes`), in the backup file. Reachable from the share sheet too ("Edit shul times").

### Share sheet

From the day sheet: a share icon beside the candle-lighting/Havdalah line (any day: the coming Shabbat; on Shabbat itself: this one). A bottom sheet with: Send as (image / text / image with caption), Language (EN / HE, default the app's), Look (Night / Print), Include (morning zmanim, Rabbeinu Tam, shul times, credit), and two buttons: Share, Print. A live preview of the image at the top of the sheet.

### Rendering and sharing

- `ShabbatCardRenderer` draws a 1080 × 1350 PNG with Canvas and StaticLayout (right-to-left for Hebrew), Night (the app's dark palette, gold accents) or Print (white, black text, same layout).
- The PNG goes to `cacheDir/share/` and out through a `FileProvider` (added to the manifest) with `ACTION_SEND`; text through `EXTRA_TEXT`; "image with caption" sends both. Print uses `PrintHelper` with the Print look.
- Hebrew: `CityData` gains `nameHe` for all 109 cities (a test asserts none is blank). Zman names in Hebrew exist (`ZmanimKeys.hebrewName`).

## Left to the builder

- The exact luach source for the readings table and the twenty test dates; the Sephardi haftarah variants to include (only where the Yom Tov/fast haftarah differs).
- Exact Sefaria index paths where the table above says "builder finds", and the Torah Or headings for Chabad Kiddush.
- The reader's link-row component for "This week" and "Megillah" (reuse the day sheet's `LinkRow` style); a special reading needs its aliyot partitioned with the first open, which today's `openAliyah = null` disables, so a small flag or a sentinel is the builder's choice; a Megillah window is a whole book outside `ReaderWindows.sequence`, so scrolling on stops at its ends.
- Card typography and spacing within the 1080 × 1350 canvas; the mockup in `brainstorm/mockups` is the reference.
- Where the share icon sits on the day sheet.

## Calls made without the user (check these)

- The special reading replaces the Parsha item's label that day (the user chose this over a second item).
- Minchah readings, Jonah, Shushan Purim and the Shabbat Minchah reading are out; the Megillot are in.
- Sephardi haftarah variants only for the Yom Tov and fast days the table introduces.
- Kiddush gets a notification button with a time window; the other table texts do not.
- The card has no notification action and no bilingual mode; the look and language are chosen on the share sheet.
- Shul-time rules anchor on sunset, candle lighting, Havdalah or sunrise only.
- Hebrew city names for the built-in list only; a city typed by hand shows its typed name.
- From the builder check: shul-time lines carry a day (eve/day); one card covers a run of consecutive holy days with one eve block each; the Sephardi haftarah variant is for Edot HaMizrach only; Kiddush outranks Arvit and Bedtime Shema among the three notification actions (priority list above).
