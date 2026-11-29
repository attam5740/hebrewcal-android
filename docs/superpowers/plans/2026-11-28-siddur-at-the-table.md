# Siddur at the table Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Birkat Hamazon, the after-blessings, Kiddush, Tefilat HaDerech and Sheva Brachot open from a Siddur section on the day sheet in the user's nusach, work offline, and Kiddush gets a time-windowed notification button that is not pushed out by the three-action limit.

**Architecture:** `Tefillot` gains a `TableText` enum and `tableRefs(kind, nusach)` beside the existing `refsFor`; the texts open in the existing prayer reader (mode "tefillah"). `PrayerWindows` gains a KIDDUSH window and a `shown(active)` priority cut. The prefetch job adds the table texts to its cache-first prayer loop.

**Tech Stack:** Kotlin, Compose day sheet, existing `SefariaRepository.expandRefs`/`siddurSections`, `PrayerWindows`, `CalendarNotificationService`. JUnit 4 tests.

**Spec:** `docs/superpowers/specs/2026-11-28-special-readings-siddur-share-card-design.md`, Part 2.

## Global Constraints

- Sefaria index paths are verified against the live index and the verification date recorded in a comment in `Tefillot.kt`, as `havdalahRefs` does.
- A text a nusach's siddur lacks falls back to the nusach named in the spec's table, and the reader shows a one-line grey note under the heading: "Shown from Nusach Sefard" / "מוצג מנוסח ספרד" (Ashkenaz: "Nusach Ashkenaz" / "נוסח אשכנז").
- Android shows at most three notification actions; the priority order is candle lighting, Havdalah, Kiddush, Shacharit, Mincha, Arvit, Birchot HaShachar, Bedtime Shema.
- `PrayerButton` keys are stored settings: adding `KIDDUSH("kiddush")` must leave the existing seven keys and the `prayer_buttons_off` semantics unchanged (new button on by default).
- Build/test command as in the readings plan; commit per task; never commit `gradle.properties`.

## Review Focus

1. Friday night with candle lighting, Arvit and Shema active: Kiddush must be among the three shown — test in Task 2.
2. Yom Tov second night: evening Kiddush opens at sunset (no candle lighting time on that day's `ShabbatTimesResult` before nightfall) — test in Task 2.
3. A nusach without a Yom Tov Kiddush (Ashkenaz index has none under Festivals, say): fallback note shown, text still opens — test in Task 1.
4. Nusach change: the prefetch refetches the new nusach's table texts on the next run — covered by Task 4's test of `tableSpecs(nusach)`.
5. Offline at the table: a text opened once opens again without network (cache-first path) — Task 3 uses `fetchTextCacheFirst` through `fetchCombined(cacheFirst = true)`; verify on the phone in airplane mode in Task 3.

---

### Task 1: Refs for the table texts

**Files:**
- Modify: `app/src/main/kotlin/com/hebrewcal/data/Tefillot.kt`
- Test: `app/src/test/kotlin/com/hebrewcal/data/TefillotTableTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  enum class TableText(val labelEn: String, val labelHe: String) {
      KIDDUSH_EVENING("Kiddush (evening)", "קידוש לליל שבת"), KIDDUSH_DAY("Kiddush (day)", "קידושא רבה"),
      KIDDUSH_YOM_TOV_EVENING("Yom Tov Kiddush (evening)", "קידוש לליל יום טוב"), KIDDUSH_YOM_TOV_DAY("Yom Tov Kiddush (day)", "קידוש ליום טוב"),
      BIRKAT_HAMAZON("Birkat Hamazon", "ברכת המזון"), AFTER_BLESSINGS("After-blessings", "ברכות אחרונות"),
      TEFILAT_HADERECH("Tefilat HaDerech", "תפילת הדרך"), SHEVA_BRACHOT("Sheva Brachot", "שבע ברכות")
  }
  data class TableRefs(val refs: List<String>, val shownFrom: Nusach?)   // shownFrom != null: a fallback
  fun Tefillot.tableRefs(kind: TableText, nusach: Nusach): TableRefs
  fun Tefillot.tableSpecs(nusach: Nusach): List<String>                   // every ref of every kind, for prefetch
  ```

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun birkatHamazonExistsInEveryNusachWithoutFallback() {
    for (n in Nusach.values()) { val r = Tefillot.tableRefs(TableText.BIRKAT_HAMAZON, n); assertTrue(r.refs.isNotEmpty()); assertNull(r.shownFrom) }
}
@Test fun ashkenazPathsMatchTheIndex() {
    assertEquals(listOf("Siddur Ashkenaz, Berachot, Birkat HaMazon"), Tefillot.tableRefs(TableText.BIRKAT_HAMAZON, Nusach.ASHKENAZ).refs)
    assertEquals(listOf("Siddur Ashkenaz, Shabbat, Shabbat Evening, Kiddush"), Tefillot.tableRefs(TableText.KIDDUSH_EVENING, Nusach.ASHKENAZ).refs)
    assertEquals(listOf("Siddur Ashkenaz, Berachot, Tefillat HaDerech"), Tefillot.tableRefs(TableText.TEFILAT_HADERECH, Nusach.ASHKENAZ).refs)
}
@Test fun aMissingTextFallsBackAndSaysSo() {
    val r = Tefillot.tableRefs(TableText.TEFILAT_HADERECH, Nusach.CHABAD)   // builder: whichever (kind, nusach) really falls back
    assertEquals(Nusach.ASHKENAZ, r.shownFrom)
}
@Test fun tableSpecsCoverEveryKind() { assertEquals(TableText.values().size, TableText.values().count { Tefillot.tableRefs(it, Nusach.SEFARD).refs.isNotEmpty() }) }
```

- [ ] **Step 2: Run to verify failure** (`--tests '*TefillotTableTest'`)

- [ ] **Step 3: Implement**

Walk each siddur's index once (`curl https://www.sefaria.org/api/v2/index/<Book>` or the app's `SiddurIndex.leaves`) to confirm each path in the spec's table and find the "builder finds" ones; Chabad Kiddush from `WikisourceText.ref(<Torah Or page>, <heading>)` with the Torah Or page constant for the Shabbat meal added beside `TORAH_OR_SHABBAT_EVE` if that page differs. Record the verification date in the KDoc.

- [ ] **Step 4: Run to verify pass; commit** `git commit -am "feat: siddur refs for the table texts in all four nusachim"`

### Task 2: Kiddush window and the three-action priority

**Files:**
- Modify: `app/src/main/kotlin/com/hebrewcal/data/PrayerWindows.kt` (`PrayerButton`, `windowsFor`, new `shown`), `app/src/main/kotlin/com/hebrewcal/data/Tefillot.kt` (`refsFor` KIDDUSH branch), `app/src/main/kotlin/com/hebrewcal/service/CalendarNotificationService.kt:256-270` (label "🍷 Kiddush"/"קידוש", use `shown`), `app/src/main/kotlin/com/hebrewcal/ui/settings/MainSettingsScreen.kt:568-575` (checklist line "קידוש · Kiddush", "Shabbat and Yom Tov, evening and day")
- Test: `app/src/test/kotlin/com/hebrewcal/data/PrayerWindowsTest.kt`

**Interfaces:**
- Produces: `PrayerButton.KIDDUSH("kiddush")` (declared after HAVDALAH); `Window.kiddushKind: TableText? = null`; `fun PrayerWindows.shown(active: List<Window>): List<Window>` (at most 3, by the spec's priority); `Tefillot.refsFor(KIDDUSH, nusach, candleKind, serviceDay, kiddushKind)` → `tableRefs(kiddushKind).refs`.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun fridayNightShowsKiddushOverArvitAndShema() {
    val active = listOf(w(CANDLE_LIGHTING), w(ARVIT), w(SHEMA_AL_HAMITA), w(KIDDUSH))
    assertEquals(listOf(CANDLE_LIGHTING, KIDDUSH, ARVIT), PrayerWindows.shown(active).map { it.button })
}
@Test fun fewerThanThreeAreAllShownInPriorityOrder() { ... }
@Test fun kiddushWindowsOnShabbat() {
    // Friday 2026-12-11, Jerusalem-free test location as the existing tests use: evening window starts at candle lighting, ends 3 h after tzeit
    val fri = PrayerWindows.windowsFor(day = date(2026, 12, 11), ...).first { it.button == KIDDUSH }
    assertEquals(TableText.KIDDUSH_EVENING, fri.kiddushKind)
    val sat = PrayerWindows.windowsFor(day = date(2026, 12, 12), ...).filter { it.button == KIDDUSH }
    assertTrue(sat.any { it.kiddushKind == TableText.KIDDUSH_DAY })   // sunrise + 3 h until mincha gedola
}
@Test fun secondNightOfYomTovOpensAtSunset() { /* Diaspora Pesach 2027-04-22 evening: window start == that day's sunset */ }
@Test fun noKiddushOnAWeekday() { ... }
```

- [ ] **Step 2: Run to verify failure**

- [ ] **Step 3: Implement**

`windowsFor`: when `shabbat.isErevShabbat || shabbat.isErevYomTov` (and the Yom Tov-into-Yom Tov second night, found by `jcal.isErevYomTovSheni`), add an evening window `[candleLighting ?: sunset, tzeit + 3 h]` with `kiddushKind` EVENING or YOM_TOV_EVENING; when `shabbat.isShabbat || shabbat.isYomTov`, a day window `[sunrise + 3 h, minchaGedola]` with DAY or YOM_TOV_DAY. `status` keeps `active` sorted by ordinal; `CalendarNotificationService` maps `PrayerWindows.shown(prayers.active)` instead of `prayers.active`. `shown`: sort by the priority list, take 3.

- [ ] **Step 4: Run all tests; commit** `git commit -am "feat: Kiddush notification button with a three-action priority"`

### Task 3: Siddur section on the day sheet

**Files:**
- Modify: `app/src/main/kotlin/com/hebrewcal/ui/calendar/DaySheet.kt` (after the learning rows' divider), `app/src/main/kotlin/com/hebrewcal/ui/reader/ReaderViewModel.kt` (`fetchCombined` result carries a note), `app/src/main/kotlin/com/hebrewcal/ui/reader/TextReaderActivity.kt` (grey note under the title when `UiState.note` is set)
- Create: `app/src/main/kotlin/com/hebrewcal/data/TableTexts.kt`
- Test: `app/src/test/kotlin/com/hebrewcal/data/TableTextsTest.kt`

**Interfaces:**
- Produces: `object TableTexts { fun rowsFor(times: ShabbatTimesResult?, now: Date, sunrise: Date?): List<TableText> }` — Kiddush rows only when `times.isErevShabbat/isErevYomTov` (from candle lighting) or `isShabbat/isYomTov` (from sunrise), then BIRKAT_HAMAZON, AFTER_BLESSINGS, TEFILAT_HADERECH, SHEVA_BRACHOT. A new intent extra `TextReaderActivity.EXTRA_NOTE` shown as the grey note; the day sheet passes `tableRefs(kind, nusach).shownFrom` as that note text.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun weekdayRowsHaveNoKiddush() = assertEquals(listOf(BIRKAT_HAMAZON, AFTER_BLESSINGS, TEFILAT_HADERECH, SHEVA_BRACHOT), TableTexts.rowsFor(weekday, noon, sunrise))
@Test fun fridayAfterCandleLightingLeadsWithEveningKiddush() { assertEquals(KIDDUSH_EVENING, TableTexts.rowsFor(erevShabbat, afterCandles, sunrise).first()) }
@Test fun shabbatMorningLeadsWithDayKiddush() { ... }
@Test fun yomTovUsesTheYomTovKiddush() { ... }
```

- [ ] **Step 2: Run to verify failure**

- [ ] **Step 3: Implement**

Day sheet: a "Siddur" / "סידור" gold header and one `LinkRow(label, "")` per row from `TableTexts.rowsFor`, each `onOpen(reader("tefillah", refs.joinToString(REF_SEPARATOR), label, false).putExtra(EXTRA_NOTE, noteFor(shownFrom)))`. The reader draws `note` in `INSTRUCTION` grey, 12sp, under the title bar when non-blank.

- [ ] **Step 4: Run tests, build, check on the phone: open Birkat Hamazon from the day sheet; then airplane mode, reopen — it must still open. Commit** `git commit -am "feat: Siddur section on the day sheet"`

### Task 4: Prefetch the table texts

**Files:**
- Modify: `app/src/main/kotlin/com/hebrewcal/service/TextPrefetchJob.kt:71-77`
- Test: `app/src/test/kotlin/com/hebrewcal/data/TefillotTableTest.kt` (add)

- [ ] **Step 1: Write the failing test** `tableSpecsHaveNoDuplicates`: `Tefillot.tableSpecs(Nusach.ASHKENAZ)` is distinct and contains the Birkat HaMazon path.
- [ ] **Step 2: Run to verify failure**
- [ ] **Step 3: Implement**: after the prayer loop, `for (spec in Tefillot.tableSpecs(prefs.nusach))` expand and `prefetchText` each ref, counted into the same failure counter.
- [ ] **Step 4: Run tests; commit** `git commit -am "feat: prefetch the siddur table texts"`

### Task 5: Documentation

- [ ] Changelog "Unreleased" bullets (Siddur section, Kiddush button); description line under "Siddur at prayer times" renamed to "Siddur" and extended ("Birkat Hamazon, Kiddush, Tefilat HaDerech and Sheva Brachot from the day sheet"); `wc -m` ≤ 4000; commit `docs: siddur at the table`.
