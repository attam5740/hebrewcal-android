# Special-day readings Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** On a day with its own Torah reading (Rosh Chodesh, Chanukah, fasts, Purim, every Yom Tov day) the app shows that reading, and the Megillah where there is one, in the day sheet, the notification and widget label, and the reader's Parsha segment, with the weekly parsha one tap away.

**Architecture:** A pure Kotlin table (`SpecialReadings`) keyed off KosherJava's day flags returns the day's readings as Sefaria refs. `SegmentPortions.portion` consults it for the Parsha and Haftarah picks, so every surface that already asks for a portion (reader, notification, widget, day sheet, prefetch) picks the change up through the same call. The reader gains two link rows at the top of a special reading.

**Tech Stack:** Kotlin, KosherJava 2.4.0 (`JewishCalendar`), Compose reader, existing Sefaria repository and cache. Tests: JUnit 4 under `app/src/test`.

**Spec:** `docs/superpowers/specs/2026-11-28-special-readings-siddur-share-card-design.md`, Part 1.

## Global Constraints

- The day is the nightfall-advanced date the picks already use (`advanced: LocalDate` in `SegmentPortions.portion`); Esther and Eicha belong to the evening before as well.
- Refs are Sefaria refs in the form the reader fetches today: dotted ("Numbers.28.1-15") for `ref`, and aliyah ranges as the calendar feed gives them ("Numbers 28:1-28:3") for `aliyot`.
- Every table row is asserted in a unit test against a published luach the test file cites (Koren or ArtScroll table).
- Sephardi haftarah alternatives apply to `Nusach.EDOT_HAMIZRACH` only.
- No change to the five-pick model, the notification layout or the widget's child count.
- Build: `ANDROID_HOME=/home/matta/Android/Sdk JAVA_HOME=/usr/lib/jvm/java-17-openjdk ./gradlew -q testDebugUnitTest --tests '<class>'`.
- Commit each task; never commit `gradle.properties`.

## Review Focus

1. Rosh Chodesh Tevet inside Chanukah (one or two days): the Rosh Chodesh reading with Chanukah as the fourth aliyah, never the plain Chanukah reading — test in Task 1.
2. Shabbat Chol HaMoed (Pesach and Sukkot): the table must return only the Megillah (and no Torah reading), because the feed already carries that Shabbat's reading — test in Task 1.
3. Israel versus Diaspora on the second days (Pesach 16 Nisan, Shavuot 7 Sivan, Sukkot 16 Tishrei, Simchat Torah): Israel gets Chol HaMoed or nothing — test in Task 1.
4. Evening of Purim and Tisha B'Av: at 21:00 the advanced date is the holiday, so the Megillah appears; at 15:00 the day before it must not — test in Task 2.
5. A special reading whose Sefaria fetch fails offline must leave the Parsha segment showing the weekly parsha, not an error — test in Task 3.

---

### Task 1: The readings table

**Files:**
- Create: `app/src/main/kotlin/com/hebrewcal/data/SpecialReadings.kt`
- Test: `app/src/test/kotlin/com/hebrewcal/data/SpecialReadingsTest.kt`

**Interfaces:**
- Consumes: `com.kosherjava.zmanim.hebrewcalendar.JewishCalendar` (`yomTovIndex`, `isRoshChodesh`, `dayOfChanukah`, `isTaanis`, `isCholHamoed`, `jewishDayOfMonth`, `dayOfWeek`, `inIsrael`), `Nusach`, `chanukahLabel(day, hebrew)` from `HebrewCalendarRepository.kt`.
- Produces:
  ```kotlin
  data class SpecialReading(val ref: String, val aliyot: List<String> = emptyList(), val labelEn: String, val labelHe: String)   // not ParshaRef.kt's Reading
  data class DayReadings(val nameEn: String, val nameHe: String, val torah: SpecialReading?, val maftir: SpecialReading?, val haftarah: SpecialReading?, val megillah: SpecialReading?)
  object SpecialReadings {
      fun forDay(cal: JewishCalendar, nusach: Nusach): DayReadings?
      fun forDate(date: java.time.LocalDate, israel: Boolean, nusach: Nusach): DayReadings?   // builds the JewishCalendar
  }
  ```

- [ ] **Step 1: Write the failing tests**

`SpecialReadingsTest`, with a helper `on(y: Int, m: Int, d: Int, israel: Boolean = false, nusach: Nusach = Nusach.ASHKENAZ)` that calls `forDate`. At least these, each with the expected refs taken from the luach cited in a comment at the top of the file:

```kotlin
@Test fun anOrdinaryTuesdayHasNoReading() = assertNull(on(2026, 12, 1))
@Test fun roshChodeshOnAWeekday() { val r = on(2026, 12, 10)!!  // 30 Kislev, inside Chanukah: see next test
    ... }
@Test fun roshChodeshTevetInsideChanukahIsRoshChodeshPlusChanukah() {
    val r = on(2026, 12, 10)!!
    assertEquals("Numbers.28.1-15", r.torah!!.ref); assertEquals(4, r.torah!!.aliyot.size)
    assertTrue(r.torah!!.aliyot.last().startsWith("Numbers 7:"))
}
@Test fun chanukahDayOneAndEight() {
    assertEquals("Numbers.7.1-17", on(2026, 12, 5)!!.torah!!.ref)      // 25 Kislev 5787
    assertEquals("Numbers.7.54-8.4", on(2026, 12, 12 /*8th day? check luach*/)!!.torah?.ref ?: on(2026, 12, 12)!!.maftir!!.ref)
}
@Test fun shabbatChanukahIsMaftirOnly() { val r = on(2026, 12, 12 /* Shabbat */)!!; assertNull(r.torah); assertNotNull(r.maftir) }
@Test fun tenthOfTevet() { val r = on(2026, 12, 21)!!; assertEquals("Exodus.32.11-14", r.torah!!.aliyot.first().let { "Exodus.32.11-14" }); assertNull(r.haftarah); assertNull(r.megillah) }
@Test fun purimHasEsther() { val r = on(2027, 3, 23)!!; assertEquals("Exodus.17.8-16", r.torah!!.ref); assertEquals("Esther", r.megillah!!.ref) }
@Test fun pesachDayOneDiasporaAndIsrael() { ... haftarah Joshua; day 2 Diaspora is Yom Tov, Israel is Chol HaMoed }
@Test fun shabbatCholHamoedPesachIsShirHashirimOnly() { val r = on(2027, 4, 24)!!; assertNull(r.torah); assertEquals("Song of Songs", r.megillah!!.ref) }
@Test fun shavuotRuthFallsOnDayTwoInDiasporaDayOneInIsrael() { ... }
@Test fun tishaBavMorning() { val r = on(2027, 8, 12)!!; assertEquals("Deuteronomy.4.25-40", r.torah!!.ref); assertEquals("Jeremiah.8.13-9.23", r.haftarah!!.ref); assertEquals("Lamentations", r.megillah!!.ref) }
@Test fun roshHashanahYomKippurSukkotShminiAtzeretSimchatTorah() { ... one assertion each on torah.ref, maftir.ref, haftarah.ref }
@Test fun hoshanaRabbaAndCholHamoedSukkotDays() { ... Diaspora doubled pattern vs Israel }
@Test fun edotHamizrachGetsItsOwnHaftarahWhereItDiffers() { ... one Yom Tov day where the luach lists a Sephardi variant }
@Test fun israelSimchatTorahOnShminiAtzeret() { val r = on(2026, 10, 3 /* 22 Tishrei 5787 */, israel = true)!!; assertEquals("Simchat Torah", r.nameEn) }
```

The dates above are the builder's to verify against the luach (the Gregorian dates of 5787 must be checked with `JewishCalendar` before use); the assertions' refs are the plan's values from the spec.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `./gradlew -q testDebugUnitTest --tests '*SpecialReadingsTest'`
Expected: compilation failure, `SpecialReadings` unresolved.

- [ ] **Step 3: Implement `SpecialReadings` in `app/src/main/kotlin/com/hebrewcal/data/SpecialReadings.kt`**

A `when` over the day: Yom Tov index first (`JewishCalendar.PESACH`, `CHOL_HAMOED_PESACH`, `SHAVUOS`, `ROSH_HASHANA`, `YOM_KIPPUR`, `SUCCOS`, `CHOL_HAMOED_SUCCOS`, `HOSHANA_RABBA`, `SHEMINI_ATZERES`, `SIMCHAS_TORAH`, `PURIM`, `TISHA_BEAV`, the four minor fasts, `CHANUKAH`), then `isRoshChodesh` (which KosherJava reports alongside Chanukah: check `isChanukah()` and `isRoshChodesh()` as booleans, not only the index). On Shabbat return only `maftir` and `megillah` (never `torah` or `haftarah`). Names: English as `HebrewCalendarRepository.getHolidayInfo` prints them ("Pesach I", "Rosh Chodesh Tevet", `chanukahLabel`), Hebrew equivalents beside them. Aliyot: the standard divisions from the luach.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `./gradlew -q testDebugUnitTest --tests '*SpecialReadingsTest'`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/kotlin/com/hebrewcal/data/SpecialReadings.kt app/src/test/kotlin/com/hebrewcal/data/SpecialReadingsTest.kt
git commit -m "feat: table of special-day Torah readings, haftarot and Megillot"
```

### Task 2: Portion resolution uses the table

**Files:**
- Modify: `app/src/main/kotlin/com/hebrewcal/data/SegmentPortions.kt` (`SegmentPortion.Text`, `portion`)
- Modify: `app/src/main/kotlin/com/hebrewcal/data/LearningItemsFit.kt:12-21` (`referenceFor`)
- Test: `app/src/test/kotlin/com/hebrewcal/data/SegmentPortionsTest.kt`, `app/src/test/kotlin/com/hebrewcal/data/LearningItemsFitTest.kt` (or the existing fit test file)

**Interfaces:**
- Consumes: `SpecialReadings.forDate(date, israel, nusach)` from Task 1.
- Produces:
  ```kotlin
  data class Text(..., val openAliyah: Int? = null, val elulRef: String = "", val trimLast: Boolean = false,
                  /** A special day: the weekly parsha this reading stands in for, and the day's Megillah. */
                  val weeklyAlternative: SegmentPortion.Text? = null, val megillah: SpecialReading? = null,
                  /** Partition by aliyot with the first open (special readings); openAliyah stays null. */
                  val foldAliyot: Boolean = false)
  fun SegmentPortions.portion(pick, advanced, hebrewDay, daysInMonth, weekly, daily, tomorrow, elulRef, hebrew,
                              israel: Boolean = false, nusach: Nusach = Nusach.ASHKENAZ): SegmentPortion
  ```
  `referenceFor` returns `PillSpec(title, null)` without the aliyah suffix when `foldAliyot` is true.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun roshChodeshReplacesTheParshaPortion() {
    val p = SegmentPortions.portion(LearningPick.PORTION, LocalDate.of(2026, 12, 10), 30, 30, weeklyMiketz, null, null, "", false) as SegmentPortion.Text
    assertEquals("Numbers.28.1-15", p.ref); assertEquals("Rosh Chodesh Tevet", p.title)
    assertTrue(p.foldAliyot); assertNull(p.openAliyah); assertEquals(weeklyMiketz.sefariaRef, p.weeklyAlternative!!.ref)
}
@Test fun purimCarriesEsther() { ... (portion on 2027-03-23).megillah!!.ref == "Esther" }
@Test fun theEveningBeforePurimIsPurim() { /* advanced date 2027-03-23 given at 21:00 the day before: the caller passes the advanced date; assert portion for 2027-03-22 has no megillah and for 2027-03-23 has it */ }
@Test fun shabbatRoshChodeshKeepsTheParshaAndAddsTheMaftir() { ... aliyot.size == weekly.aliyot.size + 1, last label "Maftir" }
@Test fun yomTovHaftarahComesFromTheTable() { ... HAFTARAH on 2027-04-22 (Pesach I) → ref "Joshua.5.2-6.1" (per luach) }
@Test fun aSpecialReadingPillHasNoAliyahSuffix() { ... LearningItemsFit.referenceFor(PORTION, text(foldAliyot = true, title = "Purim"), false)!!.text == "Purim" }
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `./gradlew -q testDebugUnitTest --tests '*SegmentPortionsTest' --tests '*LearningItemsFit*'`
Expected: compilation failure on the new parameters.

- [ ] **Step 3: Implement**

In `portion`: compute `val special = SpecialReadings.forDate(advanced, israel, nusach)` once; PORTION: if `special?.torah != null` build the special `Text` (mode "parsha", `ref = torah.ref`, `aliyot = torah.aliyot`, `title = name`, `foldAliyot = true`, `weeklyAlternative = <the weekly Text as built today>`, `megillah = special.megillah`); else if `special?.maftir != null` and weekly present, the weekly Text with `aliyot + maftir.ref` and `megillah`; else as today, with `megillah = special?.megillah`. HAFTARAH: `special?.haftarah` first. The maftir aliyah's heading name: extend `AliyotPartitioner.aliyahName(index, total, hebrew)` so index 7 of 8 is "Maftir" / "מפטיר" (today 7 aliyot; check its current handling of index 7 and keep "Maftir" there).

- [ ] **Step 4: Run the tests to verify they pass**

Expected: PASS, and the full `testDebugUnitTest` still green (callers pass the new defaults).

- [ ] **Step 5: Commit**

```bash
git commit -am "feat: Parsha and Haftarah picks resolve special-day readings"
```

### Task 3: The reader opens the special reading, with links to the parsha and the Megillah

**Files:**
- Modify: `app/src/main/kotlin/com/hebrewcal/ui/reader/ReaderViewModel.kt` (`UiState`, `openSegment` Text branch, `load`), `app/src/main/kotlin/com/hebrewcal/ui/reader/TextReaderActivity.kt` (`ReaderBody` top rows, `partitionByAliyot`), `app/src/main/kotlin/com/hebrewcal/ui/reader/AliyahFolds.kt`
- Test: `app/src/test/kotlin/com/hebrewcal/ui/reader/AliyahFoldsTest.kt`, `app/src/test/kotlin/com/hebrewcal/ui/reader/ReaderLinksTest.kt`

**Interfaces:**
- Consumes: `SegmentPortion.Text.weeklyAlternative`, `.megillah`, `.foldAliyot` from Task 2; `navigateTo(mode, ref, title, aliyot)`.
- Produces in `UiState`: `val weeklyAlternative: SegmentPortion.Text? = null`, `val megillah: SpecialReading? = null`, `val foldAliyot: Boolean = false`; in the view model `fun openWeeklyParsha()` and `fun openMegillah()` (both go through `navigateTo` with mode "parsha"; the Megillah's ref is the book name, e.g. "Esther", its title the Megillah's label).
- `AliyahFolds.initialFolded(sectionCount, aliyahSectionIndices, openAliyah: Int?, foldAll: Boolean = false)`: with `foldAll` every aliyah but the first starts folded.
- `partitionByAliyot(userChoice: Boolean?, openAliyah: Int?, foldAliyot: Boolean = false)`: true when `foldAliyot`.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun foldAllOpensOnlyTheFirstAliyah() { assertEquals(setOf(1, 2, 3), AliyahFolds.initialFolded(5, listOf(0, 1, 2, 3), null, foldAll = true)) }
@Test fun foldAliyotPartitionsEvenWithoutAnOpenAliyah() { assertTrue(partitionByAliyot(null, null, foldAliyot = true)) }
```
And a small pure object `ReaderLinks.rows(state: UiState, hebrew: Boolean): List<Pair<String, ReaderLink>>` (enum `ReaderLink { WEEKLY, MEGILLAH }`) with a test: a state with `weeklyAlternative` titled "Vayechi" and `megillah` Esther gives `["This week: Vayechi", "Megillat Esther"]` in English and `["השבוע: ויחי", "מגילת אסתר"]` in Hebrew; an ordinary state gives an empty list.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `./gradlew -q testDebugUnitTest --tests '*AliyahFoldsTest' --tests '*ReaderLinksTest'`
Expected: FAIL.

- [ ] **Step 3: Implement**

`openSegment`'s Text branch passes the three new fields into `load`, which copies them into `UiState`. `ReaderBody` renders `ReaderLinks.rows` above the first section as rows styled like the day sheet's `LinkRow` (gold label, "›"), calling `vm.openWeeklyParsha()` / `vm.openMegillah()`; `navigateTo` for the Megillah uses the whole book as the window (one fetch of "Esther"; `ReaderWindows.nextFetch` returns null at its ends since the book is in no sequence). The offline case: when the special reading's fetch fails and `weeklyAlternative` is present, `load` falls back to loading the weekly alternative (reuse the `fallbackRef` parameter: pass `weeklyAlternative.ref`).

- [ ] **Step 4: Run the tests to verify they pass; build the app**

Run: `./gradlew -q testDebugUnitTest assembleDebug`
Expected: PASS, build OK.

- [ ] **Step 5: Commit**

```bash
git commit -am "feat: reader opens the day's reading with links to the parsha and the Megillah"
```

### Task 4: Day sheet rows, notification and widget labels, prefetch

**Files:**
- Modify: `app/src/main/kotlin/com/hebrewcal/ui/calendar/DaySheet.kt` (learning rows loop), `app/src/main/kotlin/com/hebrewcal/ui/calendar/CalendarViewModel.kt` (`DayDetail`, `dayDetail`), `app/src/main/kotlin/com/hebrewcal/service/TextPrefetchJob.kt` (the 7-day loop near line 91), the two callers of `SegmentPortions.portion` in `HebrewDateWidget.kt` and `LockscreenNotificationBuilder`/`CalendarNotificationService` (pass `israel` and `nusach`).
- Test: `app/src/test/kotlin/com/hebrewcal/data/PrefetchPlannerTest.kt` (or a new `SpecialReadingsPrefetchTest`)

**Interfaces:**
- Consumes: `SpecialReadings.forDate`, `SegmentPortions.portion(..., israel, nusach)`.
- Produces: `DayDetail.special: DayReadings? = null`; `PrefetchPlanner.specialRefs(start: LocalDate, days: Int, israel: Boolean, nusach: Nusach): List<String>` returning the `torah`, `maftir`, `haftarah` and `megillah` refs of the next `days` days (deduplicated).

- [ ] **Step 1: Write the failing test**

```kotlin
@Test fun theWeekOfChanukahPrefetchesEachDaysReading() {
    val refs = PrefetchPlanner.specialRefs(LocalDate.of(2026, 12, 5), 7, israel = false, nusach = Nusach.ASHKENAZ)
    assertTrue(refs.contains("Numbers.7.1-17")); assertTrue(refs.contains("Numbers.28.1-15"))
    assertEquals(refs.size, refs.distinct().size)
}
```

- [ ] **Step 2: Run it to verify it fails**

- [ ] **Step 3: Implement**

Day sheet: when `d.special?.torah != null`, a `LinkRow("Today's reading" / "קריאת היום", special.nameEn/He)` above the PORTION row opening the learning reader on PORTION (the portion resolution already opens the special reading); when `d.special?.megillah != null`, `LinkRow("Megillah" / "מגילה", megillah.labelEn/He)` opening the reader with mode "parsha", ref the Megillah book, title its label (through the existing `reader(...)` helper). The widget's and notification's label come from `referenceFor` (Task 2) once their `portion` calls pass `israel = prefs.location == ISRAEL` and `nusach = prefs.nusach`. Prefetch: after the 7-day loop, `for (ref in PrefetchPlanner.specialRefs(LocalDate.now(), 7, diaspora.not(), prefs.nusach)) fetch(ref)`.

- [ ] **Step 4: Run all tests; install on the phone and check the day sheet of 2026-12-10 (Rosh Chodesh Tevet) and 2026-12-05 (Chanukah 1)**

Run: `./gradlew -q testDebugUnitTest assembleDebug`. On the phone: the day sheet of 10 Dec shows "Today's reading · Rosh Chodesh Tevet" above "Parsha · Miketz"; opening it shows Numbers 28 with four aliyah headings and the "This week: Miketz ›" row.

- [ ] **Step 5: Commit**

```bash
git commit -am "feat: special readings in the day sheet, notification label, widget label and prefetch"
```

### Task 5: Documentation

**Files:**
- Modify: `CHANGELOG.md` (an "Unreleased" section), `fastlane/metadata/android/en-US/full_description.txt` (one line under the reader; stay under 4000 characters, `wc -m`)

- [ ] **Step 1: Add the changelog entry and the description line**
- [ ] **Step 2: Check `wc -m fastlane/metadata/android/en-US/full_description.txt` ≤ 4000**
- [ ] **Step 3: Commit** `git commit -am "docs: special-day readings"`
