# Personal Dates and Chanukah Candles Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Let the user keep yahrzeits, Hebrew birthdays (with bar/bat mitzvah) and wedding dates that recur by the Hebrew date, shown on the calendar surfaces with silenceable advance reminders; and show the Chanukah candle count.

**Architecture:** Entries live as one JSON string in DataStore (so the existing key/value `SettingsBackup` carries them). Pure Kotlin objects compute Hebrew dates, yearly occurrences and which reminders are active; the existing midnight/nightfall refresh in `CalendarNotificationService` renders them into the persistent notification, the date widget and a one-time alert. A Settings screen manages the list.

**Tech Stack:** Kotlin, Compose, Glance 1.0, RemoteViews, DataStore, kotlinx.serialization, KosherJava (`JewishDate`, `JewishCalendar`), JUnit 4.

**Spec:** `docs/superpowers/specs/2026-11-27-learning-picks-and-personal-dates-design.md` (Parts 2 and 3). Runs after `docs/superpowers/plans/2026-11-27-learning-picks-and-daf-yomi.md`.

## Global Constraints

- Same branch and rules as the learning-picks plan: no version bump/tag/release/push to main/F-Droid push until the user explicitly asks; test APKs signed into `/tmp/hebrewcal-test/`.
- Test command: `ANDROID_HOME=/home/matta/Android/Sdk JAVA_HOME=/usr/lib/jvm/java-17-openjdk ./gradlew :app:testDebugUnitTest --tests '<FQCN>'`.
- KosherJava month numbers: Nisan = 1 … Adar = 12, Adar II = 13; Tishrei = 7, Cheshvan = 8, Kislev = 9.
- Reminders are posted by the existing refresh at civil midnight (no exact-alarm scheduling); one alert per entry per occurrence.
- Glance: no `cornerRadius()`; ≤10 children per container.

## Review Focus

1. **Gregorian date entered for an evening event** — "after sunset" checked moves the Hebrew date to the next day (2026-11-22 after sunset = 13 Kislev 5787, not 12). Test in Task 2 (`afterSunsetAdvancesOneDay`).
2. **Several entries on the same day / overlapping reminder windows** — all listed in date order; the collapsed notification shows a count. Test in Task 3 (`overlappingRemindersSortedByDate`).
3. **Editing an entry's date after silencing its reminder** — the silence is keyed by entry id + occurrence Hebrew year, so a changed date to a different occurrence shows again. Test in Task 3 (`silenceIsPerOccurrence`).
4. **Restoring a backup that contains entries made on another phone** — entries and silences restored; reminders recomputed, no duplicate alerts for silenced or already-alerted occurrences. Test in Task 1 (`backupRoundTripKeepsEntriesAndSilences`).
5. **Malformed or empty stored JSON** (hand-edited backup) — app keeps working with an empty list; the bad value is not overwritten until the user saves. Test in Task 1 (`malformedJsonGivesEmptyList`).

---

### Task 1: Entry model and storage

**Files:**
- Create: `app/src/main/kotlin/com/hebrewcal/data/PersonalDate.kt`
- Modify: `app/src/main/kotlin/com/hebrewcal/data/UserPreferences.kt` (keys + repository functions)
- Test: `app/src/test/kotlin/com/hebrewcal/data/PersonalDateTest.kt`

**Interfaces:**
- Produces:
```kotlin
@Serializable enum class Occasion { YAHRZEIT, BIRTHDAY, WEDDING }
@Serializable enum class Sex { FEMALE, MALE }
@Serializable data class HebrewDay(val year: Int, val month: Int, val day: Int)   // KosherJava numbering
@Serializable data class PersonalDate(
    val id: String,                 // UUID
    val name: String,
    val occasion: Occasion,
    val sex: Sex? = null,           // birthdays only; needed for bar/bat mitzvah
    val hebrew: HebrewDay,
    val gregorian: String? = null,  // ISO date as entered, display only
    val afterSunset: Boolean = false,
    val leadDays: Int? = null,      // null = no advance reminder; allowed 0,1,3,7,14,30
    val note: String = ""
)
object PersonalDates { fun decode(json: String?): List<PersonalDate>; fun encode(list: List<PersonalDate>): String }
```
- Produces: keys `PERSONAL_DATES = stringPreferencesKey("personal_dates")`, `PERSONAL_SILENCED = stringPreferencesKey("personal_silenced")` (comma-separated `"<id>@<hebrewYear>"`), `PERSONAL_ALERTED` (same format: occurrences already alerted). `UserPreferences.personalDates: List<PersonalDate>`, `silenced: Set<String>`, `alerted: Set<String>`; repository `savePersonalDate(d)`, `deletePersonalDate(id)`, `silence(key: String)`, `markAlerted(key: String)`.

- [ ] **Step 1: Failing tests:** `encodeDecodeRoundTrip`; `malformedJsonGivesEmptyList` (`decode("{oops") == emptyList()`, `decode(null) == emptyList()`); `unknownFieldsAreIgnored`; `backupRoundTripKeepsEntriesAndSilences` (`SettingsBackup.fromJson(SettingsBackup.toJson(mapOf("personal_dates" to encoded, "personal_silenced" to "a@5787")))` returns both values unchanged).
- [ ] **Step 2: Run** → FAIL. **Step 3: Implement** (`Json { ignoreUnknownKeys = true }`, decode wrapped in `runCatching`). **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat: personal date model and storage`.

### Task 2: Hebrew date conversion and yearly occurrences

**Files:**
- Create: `app/src/main/kotlin/com/hebrewcal/data/PersonalCalendar.kt`
- Test: `app/src/test/kotlin/com/hebrewcal/data/PersonalCalendarTest.kt`

**Interfaces:**
- Produces:
```kotlin
object PersonalCalendar {
    fun fromGregorian(date: LocalDate, afterSunset: Boolean): HebrewDay
    /** The occurrence of [entry] in Hebrew year [year], as a Gregorian date (the daytime of that Hebrew date). */
    fun occurrence(entry: PersonalDate, year: Int): LocalDate
    /** The first occurrence on or after [from] (a civil date), and its Hebrew year. Yahrzeits never before the first anniversary. */
    fun next(entry: PersonalDate, from: LocalDate): Pair<Int, LocalDate>
    /** "Bat mitzvah" / "Bar mitzvah" label key when [year] is the 12th (female) / 13th (male) Hebrew birthday, else null. */
    fun milestone(entry: PersonalDate, year: Int): Milestone?
    /** Years since the stored year (yahrzeit count, age, anniversary). */
    fun count(entry: PersonalDate, year: Int): Int
}
enum class Milestone { BAT_MITZVAH, BAR_MITZVAH }
```
- Month rules inside `occurrence`:
  - stored month 13 (Adar II) or 12 in a leap stored year (Adar I): target leap year keeps 13 / 12; target plain year → 12.
  - stored month 12 in a plain stored year: target leap year → **13 for BIRTHDAY and WEDDING**, **12 (Adar I) for YAHRZEIT**.
  - any stored day beyond the target month's length (30 Cheshvan or 30 Kislev in a short year; 30 Adar I in a plain year) → the month's last day (29).

- [ ] **Step 1: Failing tests:**
  - `gregorianToHebrew`: `fromGregorian(2026-11-22, false) == HebrewDay(5787, 9, 12)`
  - `afterSunsetAdvancesOneDay`: `fromGregorian(2026-11-22, true) == HebrewDay(5787, 9, 13)`
  - `occurrenceRoundTrips`: an entry stored as `fromGregorian(2026-11-22,false)` → `occurrence(entry, 5787) == 2026-11-22`
  - `plainAdarYahrzeitGoesToAdarIInLeapYear` / `plainAdarBirthdayGoesToAdarIIInLeapYear`: pick the stored plain year and target leap year with `JewishDate.isJewishLeapYear` in the test; assert the target `JewishDate(occurrence).jewishMonth` is 12 / 13 respectively
  - `adarIIStaysAdarII`, `leapAdarFallsToAdarInPlainYear`
  - `shortCheshvanClampsTo29`: stored 30 Cheshvan; find a target year with `!JewishDate(y,8,1).isCheshvanLong` (loop from stored+1) → day 29; same for Kislev with `isKislevShort`
  - `barMitzvahAt13Male`, `batMitzvahAt12Female`, `noMilestoneWithoutSex`
  - `yahrzeitStartsAtFirstAnniversary`: `next(yahrzeit stored 5786, from = the date of passing itself).first == 5787`
  - `nextIsOnOrAfterFrom`: from the occurrence date itself returns that year
- [ ] **Step 2: Run** → FAIL. **Step 3: Implement** with `JewishDate`/`JewishCalendar`. **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat: Hebrew-date conversion and yearly occurrences for personal dates`.

### Task 3: What to show today — lines, reminders, alerts

**Files:**
- Create: `app/src/main/kotlin/com/hebrewcal/data/PersonalAgenda.kt`
- Test: `app/src/test/kotlin/com/hebrewcal/data/PersonalAgendaTest.kt`

**Interfaces:**
- Produces:
```kotlin
data class AgendaItem(val entry: PersonalDate, val hebrewYear: Int, val date: LocalDate, val daysAway: Int,
                      val kind: Kind, val milestone: Milestone?, val count: Int) {
    enum class Kind { TODAY, BEGINS_TONIGHT, UPCOMING }
    val key: String get() = "${entry.id}@$hebrewYear"
}
object PersonalAgenda {
    /** [today] civil date; [afterNightfall] true once tzet has passed (yahrzeit "begins tonight" for tomorrow's). */
    fun items(entries: List<PersonalDate>, today: LocalDate, afterNightfall: Boolean, silenced: Set<String>): List<AgendaItem>
    /** Upcoming items whose reminder period started today and have not been alerted. */
    fun alertsDue(items: List<AgendaItem>, alerted: Set<String>): List<AgendaItem>
    fun onDay(entries: List<PersonalDate>, date: LocalDate): List<AgendaItem>   // day sheet / calendar marks
    fun line(item: AgendaItem, hebrew: Boolean): String
}
```
- Rules: TODAY when `date == today`; BEGINS_TONIGHT when YAHRZEIT, `date == today + 1` and `afterNightfall`; UPCOMING when `1 <= daysAway <= entry.leadDays` and key not in `silenced` (TODAY/BEGINS_TONIGHT are never silenced). Sorted by `date`, then name. `alertsDue`: UPCOMING items with `daysAway == entry.leadDays` (or the first day in the window when the entry was created inside it — `daysAway <= leadDays` and key not in `alerted`).
- Lines (en / he):
  - TODAY yahrzeit: `"Yahrzeit: {name} · {count}"` / `"יארצייט: {name} · {count}"`; birthday: `"{name}'s Hebrew birthday · {count}"` / `"יום הולדת עברי: {name} · {count}"`; milestone: `"Bat mitzvah: {name}"` / `"בת מצווה: {name}"`, `"Bar mitzvah: {name}"` / `"בר מצווה: {name}"`; wedding: `"Wedding anniversary: {name} · {count}"` / `"יום נישואין: {name} · {count}"`
  - BEGINS_TONIGHT: `"Yahrzeit of {name} begins tonight — light a candle"` / `"יארצייט {name} מתחיל הלילה — הדלקת נר"`
  - UPCOMING: `"{occasion} of {name} in {n} days — {hebrewDate}"` / `"{occasion} {name} בעוד {n} ימים — {hebrewDate}"` ("tomorrow"/"מחר" for 1)

- [ ] **Step 1: Failing tests:** `todayLineForYahrzeit`; `beginsTonightOnlyAfterNightfall`; `upcomingWithinLeadDays` (lead 7, 5 days away → UPCOMING, 8 days → none); `silenceIsPerOccurrence` (silenced `"id@5787"` hides 5787's UPCOMING but not 5788's); `silenceNeverHidesToday`; `overlappingRemindersSortedByDate`; `alertOnceWhenWindowOpens` (`alertsDue` returns it on the first day, not after `alerted` contains the key); `entryCreatedInsideWindowAlertsOnce`; `milestoneLine`.
- [ ] **Step 2: Run** → FAIL. **Step 3: Implement.** **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat: personal-date agenda, reminder windows and alerts`.

### Task 4: Personal dates screen (list and editor)

**Files:**
- Create: `app/src/main/kotlin/com/hebrewcal/ui/settings/PersonalDatesScreen.kt`, `PersonalDateEditor.kt`
- Modify: `ui/settings/SettingsActivity.kt` (navigation entry), `ui/settings/MainSettingsScreen.kt` (row "Personal dates" with count), `ui/settings/SettingsViewModel.kt`
- Test: `app/src/test/kotlin/com/hebrewcal/ui/settings/PersonalDateFormTest.kt`

**Interfaces:**
- Consumes: Task 1 repository functions; `PersonalCalendar.fromGregorian`, `next`.
- Produces: `internal data class PersonalDateForm(name, occasion, sex, useHebrew, gregorian: LocalDate?, afterSunset, hebrew: HebrewDay?, leadDays: Int?, note)` with `fun resolvedHebrew(): HebrewDay?` and `fun toEntry(id: String): PersonalDate?` (null when name blank or no date); `fun PersonalDate.toForm()`.
- List: card style of Settings; each row: occasion emoji (🕯️ yahrzeit, 🎂 birthday, 💍 wedding), name, Hebrew date (gematria in Hebrew UI), "in N days"; sorted by `next`; **+ Add**; tap → editor; delete with confirm dialog.
- Editor: name field; occasion segmented chips; girl/boy chips (birthday only); Gregorian ⇄ Hebrew switch; Gregorian → Material3 `DatePicker` + "After sunset" checkbox; Hebrew → day / month (Adar I & II listed when the chosen year is leap) / year pickers; reminder chips (None, Same day, 1, 3, 7, 14, 30 days); note; live preview "→ ט״ו אדר תשמ״ה"; Save disabled until `toEntry` is non-null.

- [ ] **Step 1: Failing tests:** `blankNameCannotSave`; `gregorianFormResolvesToHebrew` (2026-11-22 after sunset → 13 Kislev 5787); `hebrewFormKeepsAdarII`; `editingKeepsId`.
- [ ] **Step 2: Run** → FAIL. **Step 3: Implement** form + screens. **Step 4: Run** → PASS.
- [ ] **Step 5: Device check:** add one of each occasion in both input modes; edit; delete; restart app — list persists.
- [ ] **Step 6: Commit** `feat: personal dates screen with Gregorian or Hebrew entry`.

### Task 5: Calendar, month widget and day sheet

**Files:**
- Modify: `ui/calendar/CalendarActivity.kt` (cell mark), `ui/widget/CalendarMonthWidget.kt` (cell mark), `ui/calendar/DaySheet.kt` (section + add link), `ui/calendar/CalendarViewModel.kt` (`DayDetail.personal: List<AgendaItem>`), `data/CalendarMonth.kt` (`DayCell.hasPersonal: Boolean`)
- Test: extend `app/src/test/kotlin/com/hebrewcal/data/CalendarMonthTest.kt` (`personalDayIsMarked`)

**Interfaces:**
- Consumes: `PersonalAgenda.onDay`.
- `CalendarMonths.hebrewMonth/gregorianMonth` gain `personalDays: Set<LocalDate> = emptySet()`; `DayCell.hasPersonal`.
- Mark: a small dot in `Color(0xFFE8A0BF)` (soft rose, distinct from holiday gold and Rosh Chodesh sky) under the date, in the app grid and the month widget.
- Day sheet: "Personal dates" section listing `PersonalAgenda.line` for that day's entries; link "+ Add a personal date on this day" → editor pre-filled with that day's Hebrew date (Hebrew mode).

- [ ] **Step 1: Failing test** `personalDayIsMarked`. **Step 2: Run** → FAIL. **Step 3: Implement.** **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat: personal dates on the calendar, month widget and day sheet`.

### Task 6: Notification lines, widget reminders, silence and alerts

**Files:**
- Create: `app/src/main/kotlin/com/hebrewcal/receiver/SilenceReminderReceiver.kt`, `res/layout/notification_personal_line.xml` (TextView + 🔕 ImageButton)
- Modify: `service/CalendarNotificationService.kt` (compute agenda each refresh; post alerts; mark alerted), `ui/notification/LockscreenNotificationBuilder.kt` (`build(..., personal: List<AgendaItem>)`, new channel `personal_dates`), `ui/widget/HebrewDateWidget.kt` (reminder line + silence `ActionCallback`), `AndroidManifest.xml` (receiver, `exported=false`)
- Test: covered by Task 3's pure tests; add `app/src/test/kotlin/com/hebrewcal/data/PersonalAgendaTest.kt` `collapsedShowsCountWhenMany` for `PersonalAgenda.collapsedSummary(items, hebrew): String?` (1 item → its line; ≥2 → "3 upcoming dates" / "3 תאריכים קרובים")

**Interfaces:**
- Consumes: `PersonalAgenda.items/alertsDue/line`, repository `silence`, `markAlerted`.
- Silence: `PendingIntent.getBroadcast` to `SilenceReminderReceiver` with extra `"key"`; receiver calls `silence(key)`, cancels that alert (notification id = `key.hashCode()`), then `CalendarNotificationService.refresh(context)` and `HebrewDateWidget().updateAll`. Widget silence uses an `ActionCallback` doing the same.
- Expanded notification: one `notification_personal_line` per item (max 3, then "+N more"); collapsed: `collapsedSummary` as one line (no silence button). TODAY/BEGINS_TONIGHT lines have no silence button.
- Alert: channel "Personal dates" (`IMPORTANCE_DEFAULT`), title = `line(item)`, tap → `CalendarActivity` with `EXTRA_DATE = item.date`, action "Silence" (same receiver).
- Widget: when room (LARGE size class from the learning-picks plan), up to 2 lines with a 🔕 tap target; SMALL shows the summary only.

- [ ] **Step 1: Failing test** `collapsedShowsCountWhenMany`. **Step 2: Run** → FAIL. **Step 3: Implement.** **Step 4: Run all tests** → PASS.
- [ ] **Step 5: Device check:** create an entry 2 days ahead with lead 3 → after a refresh (toggle airplane mode / change time zone to trigger `DateChangeReceiver`, or reinstall) the alert appears once, the notification and widget show the line; tap 🔕 on the widget → it disappears from both; the on-day line still appears on the day (set an entry for today to check).
- [ ] **Step 6: Commit** `feat: personal-date lines and silenceable reminders on the notification and widget`.

### Task 7: Chanukah candle count

**Files:**
- Modify: `app/src/main/kotlin/com/hebrewcal/data/HebrewCalendarRepository.kt:185-200, 255-265`
- Test: extend `app/src/test/kotlin/com/hebrewcal/data/HebrewCalendarRepositoryTest.kt` (or the existing holiday-label test file)

**Interfaces:**
- Produces: `fun chanukahLabel(day: Int, hebrew: Boolean): String` = `"Chanukah 🕯️$day"` / `"חנוכה 🕯️$day"` (day 1..8). Used for the holiday name everywhere it is shown (notification, widget, day sheet); replaces `"Chanukah Day $day"` and the Hebrew mapping that labelled only day 1.

- [ ] **Step 1: Failing tests:** `everyChanukahDayCarriesItsCount` (days 1..8 in both languages); `chanukahLabelOnTheRealDate` (25 Kislev 5787 → day 1 label; 2 Tevet 5787 → day 8, accounting for a 29- or 30-day Kislev via KosherJava).
- [ ] **Step 2: Run** → FAIL. **Step 3: Implement.** **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat: Chanukah shows the candle count`.

### Task 8: Docs

- [ ] **Step 1:** `CHANGELOG.md` `## Unreleased`: personal dates (yahrzeit, birthday with bar/bat mitzvah, wedding; Gregorian or Hebrew entry; after-sunset; reminders that stay until the day and can be silenced); Chanukah 🕯️ count.
- [ ] **Step 2:** README feature list and F-Droid `full_description.txt` (privacy line: personal dates stay on the device and in the user's own backup file).
- [ ] **Step 3: Commit** `docs: personal dates and Chanukah candles`.
