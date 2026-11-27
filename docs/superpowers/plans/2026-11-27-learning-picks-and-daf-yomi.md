# Learning Picks and Daf Yomi Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the Tehillim/Parsha/Chitas buttons with five user-chosen learning picks (Tehilim, Portion, Haftarah, Tanya, Daf Yomi) that drive one segmented reader, the notification, the widget and the day sheet; add Daf Yomi from Sefaria.

**Architecture:** One reader, one segment per pick. Each segment is today's portion opened in the existing single-mode reader path (`ReaderViewModel.load` + `ReaderWindows` + `EdgePull`), with a new `daf` mode modelled as one virtual book whose "chapters" are the Daf Yomi cycle's sections in order. The ViewModel keeps each segment's state so switching segments restores it. The Chitas multi-leg machinery is deleted.

**Tech Stack:** Kotlin, Jetpack Compose, Glance 1.0 widgets, RemoteViews notification, DataStore preferences, KosherJava, Sefaria REST API, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-11-27-learning-picks-and-personal-dates-design.md` (Part 1). Part 2 (personal dates) and Part 3 (Chanukah) are in `docs/superpowers/plans/2026-11-27-personal-dates-and-chanukah.md`.

## Global Constraints

- Work on branch `feat/learning-picks` off the current `feat/ui-polish-nov22` HEAD. **No version bump, tag, GitHub release, push to main or F-Droid push** until the user explicitly asks.
- Host build/test: `ANDROID_HOME=/home/matta/Android/Sdk JAVA_HOME=/usr/lib/jvm/java-17-openjdk ./gradlew :app:testDebugUnitTest` (single class: `--tests '<FQCN>'`). Never commit `org.gradle.java.home` in `gradle.properties`.
- Test builds for the phone: `assembleRelease`, signed with `~/.android/hebrewcal-release.keystore` (pass file `~/.android/hebrewcal-release.pass`, never printed) via `/home/matta/Android/Sdk/build-tools/34.0.0/apksigner` into `/tmp/hebrewcal-test/`, never `dist/`.
- Pick order everywhere: **Tehilim, Portion, Haftarah, Tanya, Daf** — right-to-left in Hebrew.
- Glance: no `cornerRadius()` (use shape drawables); ≤10 children per container.
- Daf Bavli text pinned to `William Davidson Edition - Vocalized Aramaic` (he) and `William Davidson Edition - English` (en), licence CC-BY-NC → credit line "Talmud text: William Davidson Edition (Koren), CC BY-NC, via Sefaria". Mishnah stand-ins use Sefaria defaults (Torat Emet he / Kulp "Mishnah Yomit" en, CC-BY); Yerushalmi Shekalim uses Guggenheimer (CC-BY). Show the credit for whatever is on screen.
- Scrolling: every segment uses `EdgePull` (72dp bottom, 160dp top) and `ReaderWindows`; no new scroll mechanism.

## Review Focus

1. **Sefaria offline or slow when a segment is first opened** — the segment shows the existing "No internet connection" state; other segments still work and switching back retries. Test in Task 5 (`segmentFailureDoesNotBlockOthers`).
2. **A Daf Yomi day with two calendar items** (e.g. `Meilah 22a` + `Mishnah Kinnim 1:1-4` on 2027-03-12) — both shown, in order, each headed. Test in Task 3 (`twoItemsOnOneDayMapToConsecutiveSections`).
3. **User turns off the segment they are reading from the reader's ⚙ row** — reader moves to the nearest remaining segment; with none left the toggle disappears and the text stays. Test in Task 5 (`disablingActiveSegmentSelectsNeighbour`).
4. **A week with no parsha (Yom Tov Shabbat) or no haftarah item** — Portion/Haftarah segment shows "Not available this week" instead of an error; notification/widget omit that item's reference text but keep the glyph. Test in Task 4 (`noParshaGivesUnavailable`).
5. **Upgrade from 1.25 with Chitas on, or restoring an old backup file** — picks derived from the old keys (Tehilim+Portion+Tanya). Test in Task 1 (`oldChitasKeysMigrate`).

---

### Task 1: Learning picks in preferences and Settings

**Files:**
- Create: `app/src/main/kotlin/com/hebrewcal/data/LearningPick.kt`
- Modify: `app/src/main/kotlin/com/hebrewcal/data/UserPreferences.kt` (fields at ~28-30, keys 185-187, read 228-230, updaters 301-311)
- Modify: `app/src/main/kotlin/com/hebrewcal/ui/settings/MainSettingsScreen.kt:245-270`, `ui/settings/SettingsViewModel.kt`
- Test: `app/src/test/kotlin/com/hebrewcal/data/LearningPickTest.kt`

**Interfaces:**
- Produces: `enum class LearningPick(val labelEn: String, val labelHe: String) { TEHILIM("Tehilim","תהילים"), PORTION("Parsha","פרשה"), HAFTARAH("Haftarah","הפטרה"), TANYA("Tanya","תניא"), DAF("Daf Yomi","דף יומי") }` (declaration order = pick order).
- Produces: `UserPreferences.learningPicks: Set<LearningPick>`; `UserPreferences.orderedPicks(): List<LearningPick>` (declaration order, filtered).
- Produces: `object LearningPicks { fun migrate(showTehillim: Boolean?, showParsha: Boolean?, chitasOn: Boolean?, stored: String?): Set<LearningPick> ; fun encode(picks: Set<LearningPick>): String }` — `stored` is the new key's value (comma-separated enum names); when non-null it wins; otherwise derive from old keys with their old defaults (`showTehillim ?: true`, `showParsha ?: true`, `chitasOn ?: false`): TEHILIM if showTehillim||chitas, PORTION if showParsha||chitas, TANYA if chitas.
- Produces: `UserPreferencesRepository.updateLearningPicks(picks: Set<LearningPick>)`, `toggleLearningPick(pick: LearningPick)`.
- Removes: `showTehillimButton`, `showParshaButton`, `chitasButtonOn` fields and their updaters (callers fixed in later tasks; until then keep compiling by leaving the fields as derived `val`s — `showTehillimButton = TEHILIM in learningPicks` etc. — deleted in Task 10).

- [ ] **Step 1: Write the failing tests** in `LearningPickTest`:
  - `freshInstallDefaultsToTehilimAndPortion`: `migrate(null,null,null,null) == setOf(TEHILIM, PORTION)`
  - `oldChitasKeysMigrate`: `migrate(false,false,true,null) == setOf(TEHILIM, PORTION, TANYA)`
  - `oldButtonsOffMigrateToNothing`: `migrate(false,false,false,null) == emptySet()`
  - `storedValueWins`: `migrate(true,true,true,"DAF,HAFTARAH") == setOf(DAF, HAFTARAH)`; `migrate(true,true,true,"") == emptySet()`
  - `unknownNamesAreIgnored`: `migrate(null,null,null,"DAF,BOGUS") == setOf(DAF)`
  - `encodeRoundTripsInPickOrder`: `encode(setOf(DAF, TEHILIM)) == "TEHILIM,DAF"`
- [ ] **Step 2: Run** `--tests 'com.hebrewcal.data.LearningPickTest'` → FAIL (unresolved `LearningPick`).
- [ ] **Step 3: Implement** `LearningPick.kt`, key `LEARNING_PICKS = stringPreferencesKey("learning_picks")`, read via `LearningPicks.migrate(old keys…, prefs[LEARNING_PICKS])` (old keys stay readable so restored 1.25 backups migrate too), updaters.
- [ ] **Step 4: Run** the test → PASS.
- [ ] **Step 5: Settings UI.** Replace the three toggles at `MainSettingsScreen.kt:245-270` with a "Daily learning" card: five rows in pick order, each `LearningGlyph(pick)` (from Task 2; until Task 2 lands use the label only) + label + checkbox bound to `toggleLearningPick`. Keep the Elul Tehillim toggle under it.
- [ ] **Step 6: Run all unit tests**, build `assembleDebug` → PASS / BUILD SUCCESSFUL.
- [ ] **Step 7: Commit** `feat: five learning picks replace the Tehillim/Parsha/Chitas switches`.

### Task 2: Glyphs and the N-segment learning toggle

**Files:**
- Create: `app/src/main/kotlin/com/hebrewcal/ui/reader/LearningGlyphs.kt` (move `drawHarp/drawScroll/drawMenorah` out of `ChitasToggle.kt`; add `drawHaftarah`, `drawDaf`)
- Create: `app/src/main/res/drawable/ic_glyph_haftarah.xml`, `ic_glyph_daf.xml`
- Create: `app/src/main/kotlin/com/hebrewcal/ui/reader/LearningToggle.kt` (replaces `ChitasToggle.kt`, deleted)
- Test: `app/src/test/kotlin/com/hebrewcal/ui/reader/LearningToggleLayoutTest.kt`

**Interfaces:**
- Produces: `@Composable fun LearningGlyph(pick: LearningPick, color: Color, modifier: Modifier = Modifier.size(24.dp))`; `fun LearningPick.glyphRes(): Int` (`R.drawable.ic_glyph_harp|scroll|haftarah|menorah|daf`).
- Produces: `@Composable fun LearningToggle(picks: List<LearningPick>, selected: LearningPick?, hebrew: Boolean, onSelect: (LearningPick) -> Unit)` — renders nothing for an empty list.
- Produces: `internal object LearningToggleLayout { fun mode(availablePx: Float, labelWidthsPx: List<Float>, glyphPx: Float, paddingPx: Float): Mode }` with `enum Mode { FULL, SHRUNK, GLYPH_ONLY }` — FULL if every segment fits glyph+label at 14sp, SHRUNK if it fits at 11sp (caller passes widths measured at 11sp in a second call), else GLYPH_ONLY.

Glyph geometry (dp units around the centre `c`, line style matching the harp/scroll; drawn identically in Compose and in the 24-viewport vectors, centre 12,12):

```
H1 Haftarah (one-roller scroll):
  roller  line x=-5, y -4.2..4.2, stroke 1.7; handles x=-5, y ±4.2..±6.3, stroke 0.9 round caps
  sheet   rounded rect x -4.6..5.2, y -3.3..3.3, corner 0.6, stroke 1.0
  curl    arc in box x 4.0..6.4, y 1.6..4.0, from 270° sweeping 180°, stroke 0.9
  text    three lines x -2.8..2.8 at y -1.4, 0.2, 1.8, stroke 0.6
D2 Daf (Talmud page):
  opening word  filled rounded rect x -2.3..2.3, y -6.8..-4.6, corner 0.35
  Gemara        lines x -2.3..2.3 at y -2.9, -0.6, 1.7, stroke 1.15
  margins       lines x ±3.5..±6.6 at y -6.6, -5.4 … 2.6 (step 1.2), stroke 0.5, both sides
  beneath       lines x -6.6..-0.5 and 0.5..6.6 at y 3.8, 5.0, 6.2, stroke 0.5
```

- [ ] **Step 1: Write failing tests** `LearningToggleLayoutTest`: `fitsFullWhenRoomy` (5 labels of 60px, glyph 24, padding 16, available 1000 → FULL); `shrinksBeforeDroppingLabels` (available 470 with 14sp widths 80 each and 11sp widths 60 each → SHRUNK); `glyphOnlyWhenEvenSmallLabelsDoNotFit` (available 250 → GLYPH_ONLY); `singleSegmentIsFull`.
- [ ] **Step 2: Run** → FAIL.
- [ ] **Step 3: Implement** `LearningToggleLayout.mode`, `LearningGlyphs.kt`, the two vector drawables, `LearningToggle` (segment styling as `ChitasToggle`: gold 0.2 wash + 0.6 border when active, `Role.Tab` semantics with English label as content description, RTL in Hebrew). Delete `ChitasToggle.kt` and point its one caller at `LearningToggle` with `listOf(PORTION, TEHILIM, TANYA)` until Task 5 rewires it.
- [ ] **Step 4: Run** tests → PASS; `assembleDebug` → BUILD SUCCESSFUL.
- [ ] **Step 5: Commit** `feat: Haftarah and Daf glyphs; N-segment learning toggle`.

### Task 3: Daf Yomi sequence and refs

**Files:**
- Create: `app/src/main/kotlin/com/hebrewcal/data/DafSequence.kt`
- Modify: `app/src/main/kotlin/com/hebrewcal/data/ParshaCalendarsParser.kt` (add `dafItems`), `data/ParshaRef.kt` (field `dafItems: List<Reading> = emptyList()`), `data/SefariaText.kt` `SefariaRefs.textUrl` (pin Davidson for Bavli titles), `data/ReaderWindow.kt`
- Test: `app/src/test/kotlin/com/hebrewcal/data/DafSequenceTest.kt`, extend `ParshaCalendarsParserTest`

**Interfaces:**
- Produces: `object DafSequence` — the cycle as one virtual book named `DafSequence.BOOK = "DafYomi"`, sections indexed 1..`size`:
  - `val size: Int`
  - `fun ref(index: Int): String` — Bavli amud `"Arakhin 10a"`, Mishnah chapter `"Mishnah Kinnim 2"`, Yerushalmi halakha `"Jerusalem Talmud Shekalim 3:2"`
  - `fun header(index: Int, hebrew: Boolean): String` — `"ערכין י׳ ע״א"` / `"Arakhin 10a"`; `"משנה קינים פרק ב׳"` / `"Mishnah Kinnim 2"`; `"ירושלמי שקלים ג׳:ב׳"` / `"Shekalim 3:2"`
  - `fun indicesFor(calendarRef: String): IntRange?` — `"Arakhin 10"` → both amudim; `"Meilah 22a"` → one; `"Mishnah Kinnim 2:1-3:1"` → chapters 2..3; `"Mishnah Kinnim 1:1-4"` → chapter 1; `"Jerusalem Talmud Shekalim 1:1-2:3"` style → halakhot range; unknown → null
  - `fun isBavli(index: Int): Boolean`
- Data (verified on Sefaria 2026-11-27), in cycle order — Bavli `(title, heTitle, first, last)`; all start at 2a except Tamid:

```
Berakhot ברכות 64a | Shabbat שבת 157b | Eruvin עירובין 105a | Pesachim פסחים 121b
[Yerushalmi] Jerusalem Talmud Shekalim שקלים — halakhot per chapter 4,5,3,5,4,4,3,4
Yoma יומא 88a | Sukkah סוכה 56b | Beitzah ביצה 40b | Rosh Hashanah ראש השנה 35a | Taanit תענית 31a
Megillah מגילה 32a | Moed Katan מועד קטן 29a | Chagigah חגיגה 27a | Yevamot יבמות 122b | Ketubot כתובות 112b
Nedarim נדרים 91b | Nazir נזיר 66b | Sotah סוטה 49b | Gittin גיטין 90b | Kiddushin קידושין 82b
Bava Kamma בבא קמא 119b | Bava Metzia בבא מציעא 119a | Bava Batra בבא בתרא 176b | Sanhedrin סנהדרין 113b
Makkot מכות 24b | Shevuot שבועות 49b | Avodah Zarah עבודה זרה 76b | Horayot הוריות 14a | Zevachim זבחים 120b
Menachot מנחות 110a | Chullin חולין 142a | Bekhorot בכורות 61a | Arakhin ערכין 34a | Temurah תמורה 34a
Keritot כריתות 28b | Meilah מעילה 22a
[Mishnah] Mishnah Kinnim קינים — 3 chapters
Tamid תמיד 25b..33b
[Mishnah] Mishnah Middot מדות — 5 chapters
Niddah נדה 73a
```

- [ ] **Step 1: Write failing tests** in `DafSequenceTest`:
  - `firstSectionIsBerakhot2a`: `ref(1) == "Berakhot 2a"`
  - `lastSectionIsNiddah73a`: `ref(size) == "Niddah 73a"`
  - `amudStepsAThenB`: `ref(i+1) == "Arakhin 10b"` where `ref(i) == "Arakhin 10a"`
  - `masechetEdgeContinues`: the section after `"Arakhin 34a"` is `"Temurah 2a"`; before `"Bava Kamma 2a"` is `"Kiddushin 82b"`
  - `standInsSitInOrder`: after `"Meilah 22a"` comes `"Mishnah Kinnim 1"`; after `"Mishnah Kinnim 3"` comes `"Tamid 25b"`; after `"Tamid 33b"` comes `"Mishnah Middot 1"`; after `"Pesachim 121b"` comes `"Jerusalem Talmud Shekalim 1:1"`
  - `wholeDafCoversBothAmudim`: `indicesFor("Arakhin 10")!!.map(::ref) == listOf("Arakhin 10a","Arakhin 10b")`
  - `twoItemsOnOneDayMapToConsecutiveSections`: `indicesFor("Meilah 22a")!!.last + 1 == indicesFor("Mishnah Kinnim 1:1-4")!!.first`
  - `mishnahRangeCoversItsChapters`: `indicesFor("Mishnah Kinnim 2:1-3:1")!!.map(::ref) == listOf("Mishnah Kinnim 2","Mishnah Kinnim 3")`
  - `headersInBothLanguages`: `header(indexOf("Arakhin 10a"), true) == "ערכין י׳ ע״א"`, `header(…, false) == "Arakhin 10a"`; `"ע״ב"` for b
  - `unknownRefIsNull`: `indicesFor("Genesis 1") == null`
  - Parser: `dafItemsAreParsedInOrder` (fixture with two "Daf Yomi" items → both `Reading`s in order, `nameHe` from displayValue)
  - ReaderWindow: `dafWindowSteps` — `ReaderWindows.nextFetch(window(BOOK, n))` == `BOOK to n+1`; `refFor(BOOK, n) == DafSequence.ref(n)`; `prevFetch` at 1 is null, `nextFetch` at `size` is null.
- [ ] **Step 2: Run** → FAIL.
- [ ] **Step 3: Implement** `DafSequence` (expand the table once into a lazy `List<Section(ref, unit, label)>`), parser `dafItems` (all items titled `"Daf Yomi"`), `SefariaRefs.textUrl` pinning (book is a Bavli title in `DafSequence` → `&vhe=…Vocalized Aramaic&ven=…English`), and `ReaderWindows`: `chapterCount(BOOK) = DafSequence.size`, `refFor(BOOK, n) = DafSequence.ref(n)`, `fromRef` not used for the Daf (the ViewModel builds the window, Task 4).
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat: Daf Yomi cycle sequence, calendar items and pinned Davidson text`.

### Task 4: Today's portion per segment, and the Daf mode

**Files:**
- Create: `app/src/main/kotlin/com/hebrewcal/data/SegmentPortions.kt`
- Modify: `app/src/main/kotlin/com/hebrewcal/ui/reader/ReaderViewModel.kt` (new `daf` branch in `load`; `extend` renumbering for the Daf)
- Modify: `TextReaderActivity.kt` `chapterSections` (Daf headers via `DafSequence.header`; credit line under the text)
- Test: `app/src/test/kotlin/com/hebrewcal/data/SegmentPortionsTest.kt`

**Interfaces:**
- Consumes: `ChitasSchedule.portionFor`, `tanyaLegRef`, `parshaDateFor`, `withDailyTanya`; `TehillimSchedule.portionFor`; `DafSequence.indicesFor`.
- Produces: `sealed interface SegmentPortion { data class Text(val mode: String, val ref: String, val title: String, val aliyot: List<String> = emptyList(), val openAliyah: Int? = null, val elulRef: String = "", val trimLast: Boolean = false) : SegmentPortion; object Unavailable : SegmentPortion; data class Daf(val indices: IntRange, val title: String) : SegmentPortion }`
- Produces: `object SegmentPortions { fun portion(pick: LearningPick, advanced: LocalDate, hebrewDay: Int, daysInMonth: Int, weekly: ParshaRef?, daily: ParshaRef?, tomorrow: ParshaRef?, elulRef: String, hebrew: Boolean): SegmentPortion }` — pure.
  - TEHILIM → `Text("tehillim", portion.sefariaRef, label, elulRef = elulRef)`
  - PORTION → `Text("parsha", weekly.sefariaRef, name, aliyot = weekly.aliyot, openAliyah = advanced.dayOfWeek.value % 7)` (0 = Rishon … 6 = Shevi'i); `weekly == null` → `Unavailable`
  - HAFTARAH → first of `weekly.haftarot` → `Text("haftarah", dottedRef, name)`; none → `Unavailable`
  - TANYA → `tanyaLegRef(daily, tomorrow)` → `Text("tanya", ref, label, trimLast = leg.trimLast)`; blank → `Unavailable`
  - DAF → union of `indicesFor` over `daily.dafItems` (in order; ranges are consecutive) → `Daf(range, title)`; none → `Unavailable`
- Produces (ViewModel): `fun loadDaf(indices: IntRange, title: String)` — fetches `DafSequence.ref(i)` for each index, flattens each response into one `Chapter(number = i, verses renumbered 1..k)`, builds `ReaderWindow(BOOK, chapters, first, last, false, false)`; `extend` for `BOOK` applies the same flattening to the fetched section.

- [ ] **Step 1: Write failing tests** `SegmentPortionsTest`: `tehilimUsesDayOfMonth`; `portionOpensTodaysAliyah` (2026-11-22, Sunday → `openAliyah == 0`; Friday 2026-11-27 → 5; Shabbat → 6); `noParshaGivesUnavailable`; `haftarahFirstOfTheWeek`; `noHaftarahGivesUnavailable`; `tanyaKeepsTrimFlag`; `dafJoinsTwoItems` (daily with `dafItems = [Meilah 22a, Mishnah Kinnim 1:1-4]` → `Daf(range)` covering both); `noDafItemGivesUnavailable`.
- [ ] **Step 2: Run** → FAIL. **Step 3: Implement** `SegmentPortions` and the ViewModel Daf branch. **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat: per-pick portion resolver and Daf reader mode`.

### Task 5: The learning reader (segments in one reader) and removing Chitas

**Files:**
- Modify: `ui/reader/ReaderViewModel.kt`, `ui/reader/TextReaderActivity.kt` (top bar, intent handling, `ReaderBody` chitas branches)
- Delete: `data/LegWindow.kt`, `ui/reader/LegRows.kt`, `LegTriggerEffect` + chitas branches in `TextReaderActivity.kt`, `ModeToggle`, `WeekBanner`, `returnToChitas`/`chitasReturn`, `extendLeg`, and their tests (`LegWindowTest`, `LegRowsTest`)
- Create: `app/src/main/kotlin/com/hebrewcal/ui/reader/SegmentState.kt`
- Test: `app/src/test/kotlin/com/hebrewcal/ui/reader/SegmentStateTest.kt`

**Interfaces:**
- Produces: intent extras `TextReaderActivity.EXTRA_SEGMENT = "segment"` (a `LearningPick.name`) with `EXTRA_MODE = "learning"`; legacy `EXTRA_MODE = "chitas"` → learning reader on the first enabled of PORTION/TEHILIM/TANYA (else first enabled pick).
- Produces: `class SegmentState(picks: List<LearningPick>, active: LearningPick?)` pure helper: `fun withPicks(newPicks: List<LearningPick>): SegmentState` (keeps `active` if still present, else the neighbour at the same position, else null), `val active: LearningPick?`, `val picks`.
- Produces (ViewModel): `fun openSegment(pick: LearningPick)`; `val segments: StateFlow<SegmentState>`; per-segment saved `(UiState, ReaderWindow?, loadedKey)` restored on return; `fun togglePick(pick: LearningPick)` writes `UserPreferencesRepository.toggleLearningPick`.
- UI: `LearningToggle(segments.picks, segments.active, …)` under the bar, replacing `ModeToggle`, `WeekBanner` and `ChitasToggle`. Each segment's `LazyListState` is `rememberSaveable` keyed by the pick, so its scroll position survives switching.

- [ ] **Step 1: Write failing tests** `SegmentStateTest`: `keepsActiveWhenStillPicked`; `disablingActiveSegmentSelectsNeighbour` ([T,P,H] active P, remove P → H; remove last → previous); `emptyPicksHaveNoActive`; `addingAPickKeepsActive`. Plus in a ViewModel-free form: `segmentFailureDoesNotBlockOthers` — model a per-segment result map where TEHILIM failed and PORTION succeeded; `SegmentState` exposes both as selectable (no global error).
- [ ] **Step 2: Run** → FAIL. **Step 3: Implement**; delete the Chitas leg code and its tests. **Step 4: Run all unit tests** → PASS; `assembleDebug` OK.
- [ ] **Step 5: Device check:** open each segment; switch away and back — position kept; pull-to-load works in every segment (72/160dp); the Daf segment shows today's daf as both amudim with headers and its credit line, and pulling past the end loads the next amud; the legacy notification `chitas` intent opens the learning reader; after nightfall a fresh open shows the next day's portions (saved segment state is dropped when the advanced date changes).
- [ ] **Step 6: Commit** `feat: one learning reader with a segment per pick; retire the Chitas leg reader`.

### Task 6: Portion with foldable aliyot, today's open

**Files:**
- Modify: `ui/reader/TextReaderActivity.kt` (`ReaderBody`: fold logic currently `foldable = mode == "tefillah" && sections.size > 1`)
- Create: `app/src/main/kotlin/com/hebrewcal/ui/reader/AliyahFolds.kt`
- Test: `app/src/test/kotlin/com/hebrewcal/ui/reader/AliyahFoldsTest.kt`

**Interfaces:**
- Consumes: `SegmentPortion.Text.openAliyah`, `AliyotPartitioner.layout`.
- Produces: `internal object AliyahFolds { fun initialFolded(sectionCount: Int, aliyahSectionIndices: List<Int>, openAliyah: Int?): Set<Int> ; fun scrollTarget(aliyahSectionIndices: List<Int>, openAliyah: Int?): Int? }` — aliyah sections other than `openAliyah` start folded; non-aliyah sections (scroll-extension chapters before/after) never fold; `openAliyah` null (opened from the navigator) → nothing folded.

- [ ] **Step 1: Failing tests:** `onlyTodaysAliyahStartsOpen` (7 aliyot at section indices 1..7, openAliyah 1 → folded {1,3,4,5,6,7}); `extensionChaptersNeverFold`; `navigatorOpenFoldsNothing`; `scrollTargetIsTodaysAliyah`.
- [ ] **Step 2: Run** → FAIL. **Step 3: Implement** and wire: Portion segment with aliyot partitioning on → aliyah headings are tappable fold headings (same row style as prayer sections), initial state from `AliyahFolds`, list scrolled to `scrollTarget` once on open. Tikkun mode ignores folding (whole range). **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat: weekly portion with tappable aliyah headings, today's open`.

### Task 7: Display options per segment, picks in the reader ⚙ row, navigator per segment

**Files:**
- Create: `app/src/main/kotlin/com/hebrewcal/ui/reader/DisplayOptions.kt`
- Modify: `ui/reader/TextReaderActivity.kt` (`ReaderBar` expanded row), `ui/reader/ReaderNav.kt` (add `NavKind.TALMUD`), `data/NavBooks.kt` (Talmud groups)
- Test: `app/src/test/kotlin/com/hebrewcal/ui/reader/DisplayOptionsTest.kt`, extend `NavBooksTest`

**Interfaces:**
- Produces: `data class DisplayOptions(val language: Boolean, val nikkud: Boolean, val teamim: Boolean, val tikkun: Boolean, val aliyot: Boolean)`; `fun DisplayOptions.Companion.forMode(mode: String): DisplayOptions` — tehillim/haftarah: lang+nikkud+teamim; parsha: all five; tanya: lang only; daf: lang+nikkud; tefillah: as today.
- Produces: `NavKind.TALMUD`: chips for the six sedarim (Zeraim…Taharot; Zeraim holds Berakhot only), then masechet chips of that seder (incl. Shekalim/Kinnim/Tamid/Middot), then a daf dial over that masechet's daf range (Kinnim/Middot: chapter dial; Shekalim: chapter dial). A pick calls `onPick("daf", DafSequence.ref(index), title, emptyList())` and the ViewModel loads that single section into the Daf segment.
- `NavBooks`: `val TALMUD: List<NavBooks.Group>` built from `DafSequence` units; `fun locateDaf(ref: String): Pair<Int, Int>?` (seder index, masechet index).
- ⚙ row: after the existing toggles, the five `LearningGlyph`s with labels; tap → `vm.togglePick(pick)`; on = `ACTIVE_GOLD`, off = `ACTIVE_GOLD.copy(alpha = 0.35f)`.
- Navigator picks replace the active segment's content (`vm.navigateTo` on that segment); tapping the already-active segment chip restores today's portion.

- [ ] **Step 1: Failing tests:** `DisplayOptionsTest` — `tanyaHasLanguageOnly`, `dafHasNikkudNotTeamim`, `onlyPortionHasTikkunAndAliyot`; `NavBooksTest` — `talmudHasSixSedarimInOrder`, `locateDafFindsArakhin` (`locateDaf("Arakhin 10a") == (Kodashim index, Arakhin index)`).
- [ ] **Step 2: Run** → FAIL. **Step 3: Implement.** **Step 4: Run** → PASS.
- [ ] **Step 5: Device check:** each segment shows only its options; toggling picks in ⚙ updates the bar at once and Settings agrees; Talmud navigator opens a chosen daf.
- [ ] **Step 6: Commit** `feat: per-segment display options, pick toggles in the reader, Talmud navigator`.

### Task 8: Notification — glyph + reference items

**Files:**
- Create: `app/src/main/res/layout/notification_learning_item.xml` (horizontal `ImageView` 16dp + `TextView` bold), `app/src/main/kotlin/com/hebrewcal/data/LearningItemsFit.kt`
- Modify: `res/layout/notification_hebrew_date.xml`, `notification_hebrew_date_expanded.xml` (replace the three pill `TextView`s with `LinearLayout`s `ll_learn_row1`, `ll_learn_row2` (expanded) and `ll_learn_c` (collapsed)), `ui/notification/LockscreenNotificationBuilder.kt` (`build(...)`: replace `tehillimActionSpec/parshaActionSpec/chitasActionLabel` params with `learningItems: List<LearningItem>`), `service/CalendarNotificationService.kt:160-180`
- Test: `app/src/test/kotlin/com/hebrewcal/data/LearningItemsFitTest.kt`

**Interfaces:**
- Produces: `data class LearningItem(val pick: LearningPick, val reference: PillSpec?)` (null reference = unavailable this week → glyph only).
- Produces: `object LearningItemsFit { data class Placed(val pick: LearningPick, val text: String?, val row: Int); fun collapsed(items, budgetPx, glyphPx, gapPx, measure): List<Placed> ; fun expanded(items, budgetPx, glyphPx, gapPx, measure): List<Placed> }`
  - collapsed: single row (row 0); shorten each reference with `PillLabelFit` candidates; if still over budget, drop text (glyph-only) from the **last** items first until it fits; never drop an item.
  - expanded: greedy fill row 0 with full (fitted) text, overflow items to row 1; never more than 2 rows; if row 1 overflows, its items shorten, then go glyph-only.
- Each item's PendingIntent opens `TextReaderActivity` with `EXTRA_MODE="learning"`, `EXTRA_SEGMENT=pick.name` (distinct request codes per pick). Text colour per pick: TEHILIM/TANYA/DAF `#FFDCB0`, PORTION/HAFTARAH `#C3F6DF`; glyph tinted the same (`setInt(id, "setColorFilter", color)`).
- References: TEHILIM `ReaderButtons.tehillimSpec`; PORTION parsha name + " · " + `AliyotPartitioner.aliyahName(openAliyah, 7, hebrew)`; HAFTARAH reading `nameHe`/`nameEn`; TANYA `tanyaLabelHe`/`tanyaLabel`; DAF daf item `nameHe`/`nameEn` joined with " · " when two.

- [ ] **Step 1: Failing tests:** `threeItemsFitOneRow`; `fiveItemsWrapToSecondRowExpanded` (row assignments 0,0,0,1,1 with the given widths); `collapsedNeverDropsAnItem` (5 items, tight budget → 5 placed, trailing ones `text == null`); `collapsedShortensBeforeGoingGlyphOnly`; `unavailableReferenceIsGlyphOnly`; `neverMoreThanTwoRows`.
- [ ] **Step 2: Run** → FAIL. **Step 3: Implement** fitter, layouts, builder, service. Remove `PillLabelFit.leadingMarginCount` if unused. **Step 4: Run** → PASS.
- [ ] **Step 5: Device check:** with 3 and with 5 picks, collapsed and expanded: nothing clipped, 5 wraps to two rows expanded, collapsed shows glyph-only tail if tight; each item opens its segment.
- [ ] **Step 6: Commit** `feat: notification shows each pick as glyph + today's reference`.

### Task 9: Widget, day sheet and prefetch follow the picks

**Files:**
- Modify: `ui/widget/HebrewDateWidget.kt` (lines ~95-150 labels, `PillRow` section ~296-360; add `override val sizeMode = SizeMode.Responsive(setOf(SMALL, LARGE))`), `ui/calendar/DaySheet.kt:195-250`, `service/TextPrefetchJob.kt:60-100`
- Test: extend `app/src/test/kotlin/com/hebrewcal/data/SegmentPortionsTest.kt` with `browsedDayShowsAllFive` for the day-sheet row helper

**Interfaces:**
- Consumes: `UserPreferences.orderedPicks()`, `SegmentPortions.portion`, `LearningItem`.
- Produces: `fun daySheetRows(picks: List<LearningPick>, isToday: Boolean): List<LearningPick>` in `SegmentPortions` — `isToday` → `picks`; else all five in pick order.
- Widget: SMALL (width < 220dp or height < 180dp) → one `Row` of glyph-only `Image`s (each clickable to its segment); LARGE → glyph + label rows as `PillRow` today. All picks present in both.
- Day sheet: rows for `daySheetRows(...)` with labels "Daily Tehilim / Parsha / Haftarah / Tanya / Daf Yomi" (Hebrew: תהילים יומי / פרשה / הפטרה / תניא / דף יומי), values from `SegmentPortions`; each opens `EXTRA_MODE="learning"`, `EXTRA_SEGMENT`, `EXTRA_ADVANCED_DATE = d.date`. Remove the Chitas row.
- Prefetch: for each enabled pick, prefetch today's and tomorrow's refs (Daf: every `DafSequence.ref(i)` in today's and tomorrow's ranges); drop the `chitasButtonOn` branch. Delete the derived `showTehillimButton/showParshaButton/chitasButtonOn` vals from Task 1.

- [ ] **Step 1: Failing test** `browsedDayShowsAllFive` (`daySheetRows(listOf(DAF), isToday=false) == LearningPick.entries`; `isToday=true` → `[DAF]`).
- [ ] **Step 2: Run** → FAIL. **Step 3: Implement.** **Step 4: Run all tests** → PASS.
- [ ] **Step 5: Device check:** small widget shows a glyph row with every pick; enlarged shows labels; day sheet today vs another day; airplane mode after a prefetch run → today's segments open.
- [ ] **Step 6: Commit** `feat: widget, day sheet and offline prefetch follow the learning picks`.

### Task 10: Docs and on-device pass

**Files:**
- Modify: `CHANGELOG.md` (`## Unreleased`), `README.md` (feature list, project tree), `fastlane/metadata/android/en-US/full_description.txt`
- No version bump, no fastlane changelog file, no `metadata/com.hebrewcal.yml` change.

- [ ] **Step 1:** Changelog under `## Unreleased`: learning picks; Daf Yomi; Haftarah glyph; reader segments with foldable aliyot; notification glyph items; widget/day sheet follow picks; Chitas folded into the picks (Tehilim + Parsha + Tanya).
- [ ] **Step 2:** README / F-Droid description: replace Chitas wording with the picks; add Daf Yomi and its licence credit.
- [ ] **Step 3:** Install a signed test APK and run the Review Focus list on the phone; record results in the commit message.
- [ ] **Step 4: Commit** `docs: learning picks and Daf Yomi`.
