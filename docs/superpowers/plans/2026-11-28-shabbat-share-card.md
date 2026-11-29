# Shareable Shabbat card Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** One tap from the day sheet makes an image and a text of the coming Shabbat's (or Yom Tov run's) times for the user's city, with optional shul times, in the app's language, shared through Android's share sheet or printed.

**Architecture:** A pure `ShabbatCard` builder turns the run of holy days, the times and the options into a `Card` model; `ShabbatCardText` formats it as text; `ShabbatCardRenderer` draws it to a 1080×1350 bitmap with Canvas and StaticLayout. A share bottom sheet on the day sheet drives both. Shul times are a JSON list in preferences, edited in Settings, with rules relative to that day's sunset, candle lighting, Havdalah or sunrise.

**Tech Stack:** Kotlin, Compose (sheet, settings screen), android.graphics Canvas/StaticLayout, `FileProvider` (androidx.core), `androidx.print:print:1.0.0` (`PrintHelper`), kotlinx.serialization for the shul-times JSON. JUnit 4 tests for every pure part.

**Spec:** `docs/superpowers/specs/2026-11-28-special-readings-siddur-share-card-design.md`, Part 3, and `brainstorm/ideas-log.md` entry 10 (mockup `brainstorm/mockups/shabbat-share-card.png`).

## Global Constraints

- Image 1080 × 1350 px PNG; Night look (background `0xFF1A1A2E`, text `0xFFE8D5B7`, gold `0xFFD4AF37`), Print look (white, black, gold kept for rules).
- Times formatted with the user's `ZmanimTimeFormat`; Hebrew cards use `ZmanimKeys.hebrewName` and the city's `nameHe`.
- Footer text (EN): "Candles {offset} min before sunset · Havdalah at {opinion}" with opinion as the Settings label ("8.5°", "42 min", "50 min", "72 min (Rabbeinu Tam)"); credit "via Hebrew Calendar" when on.
- The card's numbers are the same `ShabbatTimes.calculate` and `ZmanimRepository.getZmanim` results the day sheet shows.
- `shul_times` is a JSON string preference included in the settings backup (the backup already round-trips every key).
- No notification action; no bilingual card.
- Build/test command as in the readings plan; commit per task; never commit `gradle.properties`.

## Review Focus

1. A run of three eves (Diaspora Shavuot Thursday–Friday + Shabbat): three candle blocks, "not before" on the second night, one Havdalah — test in Task 3.
2. A shul rule anchored on Havdalah for an eve line (nonsense): the builder reports it as "—" rather than crashing — test in Task 2.
3. A city typed by hand (not in the list) on a Hebrew card: its typed name is used — test in Task 1.
4. The week daylight saving ends: the clock-change line appears, and only that week — test in Task 3.
5. Sharing twice in a row must not reuse a stale PNG: file name carries the date and look — Task 5 checks on the phone.

---

### Task 1: Hebrew city names

**Files:**
- Modify: `app/src/main/kotlin/com/hebrewcal/data/CityDatabase.kt` (`CityData` gains `val nameHe: String = ""`; every entry filled)
- Test: `app/src/test/kotlin/com/hebrewcal/data/CityDatabaseTest.kt`

- [ ] **Step 1: Write the failing tests**: `everyCityHasAHebrewName` (none blank, all contain a Hebrew letter); `displayNameHe` returns "ירושלים" for Jerusalem; `CityDatabase.hebrewNameFor(typed: String): String` returns the Hebrew name for a listed city's English name and the typed string otherwise.
- [ ] **Step 2: Run to verify failure**
- [ ] **Step 3: Implement**: fill all 109 names (standard Hebrew spellings, e.g. ניו יורק, לונדון, מלבורן); add `hebrewNameFor`.
- [ ] **Step 4: Run; commit** `git commit -am "feat: Hebrew names for the built-in cities"`

### Task 2: Shul times model and storage

**Files:**
- Create: `app/src/main/kotlin/com/hebrewcal/data/ShulTimes.kt`
- Modify: `app/src/main/kotlin/com/hebrewcal/data/UserPreferences.kt` (`shulTimes: List<ShulLine>` in `UserPreferences`, key `SHUL_TIMES = stringPreferencesKey("shul_times")`, `updateShulTimes(lines)`)
- Test: `app/src/test/kotlin/com/hebrewcal/data/ShulTimesTest.kt`, add a round-trip case to `SettingsBackupTest`

**Interfaces:**
- Produces:
  ```kotlin
  @Serializable enum class ShulDay { EVE, DAY }
  @Serializable enum class Anchor { SUNSET, CANDLE_LIGHTING, HAVDALAH, SUNRISE }
  @Serializable data class ShulLine(val id: String, val label: String, val day: ShulDay, val time: String? = null /* "HH:mm" */, val anchor: Anchor? = null, val minutes: Int = 0)
  object ShulTimes {
      fun encode(lines: List<ShulLine>): String; fun decode(stored: String?): List<ShulLine>
      data class DayTimes(val sunset: Date?, val candleLighting: Date?, val havdalah: Date?, val sunrise: Date?)
      /** The clock time of a line on its day, or null when its anchor has no time that day. */
      fun resolve(line: ShulLine, times: DayTimes, zone: TimeZone, date: LocalDate): Date?
  }
  ```

- [ ] **Step 1: Write the failing tests**: encode/decode round trip with Hebrew labels; `resolve` of "sunset − 10" gives sunset minus 10 minutes; a fixed "09:00" resolves on the given date in the zone; an eve line anchored on HAVDALAH with `havdalah = null` resolves to null; backup round trip keeps `shul_times` verbatim.
- [ ] **Step 2: Run to verify failure**
- [ ] **Step 3: Implement** (`Json { ignoreUnknownKeys = true }`, as `PersonalDates`).
- [ ] **Step 4: Run; commit** `git commit -am "feat: shul times model, storage and backup"`

### Task 3: Card builder and text

**Files:**
- Create: `app/src/main/kotlin/com/hebrewcal/data/ShabbatCard.kt`, `app/src/main/kotlin/com/hebrewcal/data/ShabbatCardText.kt`
- Test: `app/src/test/kotlin/com/hebrewcal/data/ShabbatCardTest.kt`, `ShabbatCardTextTest.kt`

**Interfaces:**
- Consumes: `ShabbatTimes.calculate`, `ZmanimRepository.getZmanim` (entries with `key`, `displayName`, `timeString`), `FastSchedule`, `JewishCalendar` (`isShabbosMevorchim`, `getMolad`, `getSpecialShabbos`, `getParshah`), `ShulTimes.resolve`, `CityDatabase.hebrewNameFor`.
- Produces:
  ```kotlin
  data class CardOptions(val hebrew: Boolean, val print: Boolean, val morningZmanim: Boolean = true, val rabbeinuTam: Boolean = true, val shulTimes: Boolean = true, val credit: Boolean = true, val roundShulToFive: Boolean = false)
  data class Eve(val name: String, val gregorian: String, val hebrewDate: String, val candleLighting: String, val sunset: String, val notBefore: Boolean)
  data class Card(val title: String, val city: String, val eves: List<Eve>, val dayName: String, val dayDates: String,
                  val morning: List<Pair<String, String>>, val havdalah: String, val rabbeinuTam: String?,
                  val shul: List<Pair<String, String>>, val notes: List<String> /* fast, mevarchim, clock change */, val footer: String, val credit: String?, val closing: String)
  object ShabbatCard {
      /** The run of consecutive holy days containing [from] or the next one; null without a location. */
      fun run(from: LocalDate, israel: Boolean): List<LocalDate>
      fun build(from: LocalDate, prefs: UserPreferences, options: CardOptions, zone: TimeZone = TimeZone.getDefault(), locale: Locale = Locale.getDefault()): Card?
  }
  object ShabbatCardText { fun format(card: Card): String }
  ```

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun aPlainWeekIsFridayEveAndShabbat() { assertEquals(listOf(d(2026,12,11), d(2026,12,12)), ShabbatCard.run(d(2026,12,8), israel = false)) }
@Test fun diasporaShavuotIntoShabbatIsThreeEves() { val c = ShabbatCard.build(d(2027,6,9), prefsNy, en)!!; assertEquals(3, c.eves.size); assertTrue(c.eves[1].notBefore); assertEquals("Shavuot · Shabbat Parashat Naso", c.title) }   // dates per luach
@Test fun hebrewCardUsesHebrewNames() { val c = ShabbatCard.build(d(2026,12,8), prefsNy, he)!!; assertEquals("ניו יורק", c.city); assertTrue(c.morning.first().first.contains("שמע")) }
@Test fun theClockChangeWeekGetsANote() { ... 2027-03-14 week in America/New_York → notes contains "clock"; the week after does not }
@Test fun shabbatMevarchimNote() { ... }
@Test fun textMatchesTheIdeasLogShape() { val t = ShabbatCardText.format(card); assertTrue(t.startsWith("🕯️ *Shabbat Parashat")); assertTrue(t.trim().endsWith("Shabbat Shalom!")) }
@Test fun shulRuleThatCannotResolveShowsADash() { ... "—" }
```

- [ ] **Step 2: Run to verify failure**
- [ ] **Step 3: Implement** (`run`: walk forward from `from` to the first day where `JewishCalendar.isAssurBemelacha` (Shabbat or Yom Tov assur bemelacha, by `inIsrael`), then extend while the next day is too; eves are the days before each run day; `build` composes the strings; `format` follows the ideas-log sample with `*bold*` and `_footer_`).
- [ ] **Step 4: Run; commit** `git commit -am "feat: Shabbat card builder and text"`

### Task 4: Renderer

**Files:**
- Create: `app/src/main/kotlin/com/hebrewcal/ui/share/ShabbatCardRenderer.kt`
- Test: `app/src/test/kotlin/com/hebrewcal/ui/share/CardLayoutTest.kt` (pure layout maths only: block heights fit 1350 for a 3-eve card with 6 shul lines)

**Interfaces:**
- Produces: `object ShabbatCardRenderer { fun render(card: Card, print: Boolean, rtl: Boolean, typeface: Typeface? = null): Bitmap }` and `internal object CardLayout { fun blocks(card: Card): List<Block>; fun fits(blocks: List<Block>): Boolean }` where `Block(val height: Int)`.
- [ ] **Step 1: Write the failing layout test**; **Step 2: run**; **Step 3: implement** (StaticLayout with `TextDirectionHeuristics.RTL` for Hebrew, two large tiles for the first candle lighting and Havdalah as in the mockup, gold rules between blocks); **Step 4: run; commit** `git commit -am "feat: Shabbat card renderer"`.

### Task 5: Share sheet, FileProvider, print

**Files:**
- Modify: `app/src/main/AndroidManifest.xml` (`<provider android:name="androidx.core.content.FileProvider" android:authorities="com.hebrewcal.share" ...>`), create `app/src/main/res/xml/share_paths.xml` (`<cache-path name="share" path="share/"/>`), `app/build.gradle` (`implementation 'androidx.print:print:1.0.0'`), `app/src/main/kotlin/com/hebrewcal/ui/calendar/DaySheet.kt` (share icon beside the candle/Havdalah line, or beside the parsha line on other days)
- Create: `app/src/main/kotlin/com/hebrewcal/ui/share/ShareCardSheet.kt`, `app/src/main/kotlin/com/hebrewcal/ui/share/ShareCard.kt` (writes the PNG to `cacheDir/share/shabbat-<date>-<night|print>.png`, builds the `ACTION_SEND` intent for image / text / both, `PrintHelper.printBitmap`)

- [ ] **Step 1: Implement the sheet**: options from the spec (Send as, Language, Look, Include toggles, Share, Print, "Edit shul times" opening Settings route `shul_times`), a preview `Image` of the rendered bitmap (rendered off the main thread, re-rendered on option change).
- [ ] **Step 2: Build and check on the phone**: share as image to a chat app, share as text, print preview opens; a second share after changing the look produces a different file name.
- [ ] **Step 3: Commit** `git commit -am "feat: share the Shabbat card as image, text or both; print"`

### Task 6: Shul times in Settings

**Files:**
- Create: `app/src/main/kotlin/com/hebrewcal/ui/settings/ShulTimesScreen.kt`
- Modify: `app/src/main/kotlin/com/hebrewcal/ui/settings/SettingsActivity.kt` (route `shul_times`), `MainSettingsScreen.kt` (a row "Shul times · זמני בית הכנסת" under Personal dates), `SettingsViewModel.kt` (`saveShulLines(lines)`)

- [ ] **Step 1: Implement**: a list of lines with add/edit/delete; the editor has label, day (Eve/Day), a switch between a fixed time (time picker) and a rule (anchor dropdown, ± minutes), and shows the resolved time for the coming Shabbat as a preview.
- [ ] **Step 2: Build; on the phone add "Mincha & Kabbalat Shabbat = sunset − 10" (Eve) and "Shacharit 9:00" (Day); the card shows both.
- [ ] **Step 3: Commit** `git commit -am "feat: shul times editor"`

### Task 7: Documentation

- [ ] Changelog "Unreleased" bullet; description: a "Share" line ("Share this week's Shabbat times as an image or text, with your shul's times") under Display, trimming elsewhere to stay ≤ 4000 (`wc -m`); commit `docs: Shabbat share card`.
