package com.hebrewcal.data

import com.hebrewcal.data.PrayerButton.ARVIT
import com.hebrewcal.data.PrayerButton.BIRCHOT_HASHACHAR
import com.hebrewcal.data.PrayerButton.CANDLE_LIGHTING
import com.hebrewcal.data.PrayerButton.HAVDALAH
import com.hebrewcal.data.PrayerButton.KIDDUSH
import com.hebrewcal.data.PrayerButton.MINCHA
import com.hebrewcal.data.PrayerButton.SHACHARIT
import com.hebrewcal.data.PrayerButton.SHEMA_AL_HAMITA
import com.kosherjava.zmanim.ComplexZmanimCalendar
import com.kosherjava.zmanim.hebrewcalendar.JewishCalendar
import com.kosherjava.zmanim.util.GeoLocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

class PrayerWindowsTest {
    private val tz = TimeZone.getTimeZone("America/New_York")

    // JewishCalendar reads the day in the JVM's zone; pin it to the test city's so a UTC CI runner agrees.
    private val savedZone = TimeZone.getDefault()
    @Before fun pinZone() = TimeZone.setDefault(tz)
    @After fun restoreZone() = TimeZone.setDefault(savedZone)
    private val lat = 40.7128
    private val lng = -74.0060
    private val all = PrayerButton.values().toSet()

    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int = 0): Date =
        Calendar.getInstance(tz).apply { clear(); set(y, m, d, h, min) }.time

    private fun status(now: Date, enabled: Set<PrayerButton> = all) =
        PrayerWindows.status(now, lat, lng, tz, false, 18, HavdalahOpinion.STANDARD_8_5, enabled)

    private fun activeAt(now: Date) = status(now).active.map { it.button }.toSet()

    private fun cal(day: Date) =
        ComplexZmanimCalendar(GeoLocation("t", lat, lng, 0.0, tz)).apply { calendar.time = day }

    @Test
    fun havdalahOpensAtHavdalahAndClosesThreeHoursLater() {
        // Motzei Shabbat Oct 24, 2026
        val havdalah = ShabbatTimes.calculate(at(2026, Calendar.OCTOBER, 24, 12), lat, lng, timeZone = tz).havdalah!!
        val tzet = cal(at(2026, Calendar.OCTOBER, 24, 12)).tzais
        val opens = Date(minOf(tzet.time, havdalah.time) - PrayerWindows.HAVDALAH_LEAD_MS)
        // Opens 10 minutes before tzet hakochavim.
        assertFalse(PrayerButton.HAVDALAH in activeAt(Date(opens.time - 60_000)))
        assertEquals(opens, status(Date(opens.time - 60_000), setOf(PrayerButton.HAVDALAH)).nextChange)
        assertTrue(PrayerButton.HAVDALAH in activeAt(Date(opens.time + 60_000)))
        assertTrue(PrayerButton.HAVDALAH in activeAt(Date(havdalah.time + 3_600_000)))
        assertFalse(PrayerButton.HAVDALAH in activeAt(Date(havdalah.time + PrayerWindows.HAVDALAH_LENGTH_MS)))
        assertFalse(PrayerButton.HAVDALAH in activeAt(at(2026, Calendar.OCTOBER, 26, 20)))   // Monday
    }

    @Test
    fun havdalahSkipsShabbatFollowedByYomTov() {
        val day = Calendar.getInstance(tz).apply { time = at(2026, Calendar.OCTOBER, 24, 12) }
        var saturday: Date? = null
        repeat(160) {
            if (saturday == null && JewishCalendar(day.time).apply { inIsrael = false }.isTomorrowShabbosOrYomTov) saturday = day.time
            day.add(Calendar.DATE, 7)
        }
        val evening = Calendar.getInstance(tz).apply { time = saturday!!; set(Calendar.HOUR_OF_DAY, 21) }.time
        assertFalse(PrayerButton.HAVDALAH in activeAt(evening))
    }

    @Test
    fun candleLightingIsOneHourEitherSide() {
        val friday = at(2026, Calendar.OCTOBER, 23, 12)
        val cl = ShabbatTimes.calculate(friday, lat, lng, timeZone = tz).candleLighting!!
        assertTrue(PrayerButton.CANDLE_LIGHTING in activeAt(Date(cl.time - 59 * 60_000)))
        assertTrue(PrayerButton.CANDLE_LIGHTING in activeAt(Date(cl.time + 59 * 60_000)))
        assertFalse(PrayerButton.CANDLE_LIGHTING in activeAt(Date(cl.time - 61 * 60_000)))
        assertFalse(PrayerButton.CANDLE_LIGHTING in activeAt(Date(cl.time + 61 * 60_000)))
        val w = status(Date(cl.time)).active.first { it.button == PrayerButton.CANDLE_LIGHTING }
        assertEquals(CandleKind.SHABBAT, w.candleKind)
        assertFalse(PrayerButton.CANDLE_LIGHTING in activeAt(at(2026, Calendar.OCTOBER, 21, 17)))  // Wednesday
    }

    @Test
    fun candleLightingOnShabbatOpensAtNightfall() {
        // Sat Sep 12, 2026 (Shabbat, Rosh Hashana): lighting for day 2 waits for nightfall.
        val cl = ShabbatTimes.calculate(at(2026, Calendar.SEPTEMBER, 12, 12), lat, lng, timeZone = tz).candleLighting!!
        assertFalse(PrayerButton.CANDLE_LIGHTING in activeAt(Date(cl.time - 60_000)))
        assertTrue(PrayerButton.CANDLE_LIGHTING in activeAt(Date(cl.time + 60_000)))
        assertFalse(PrayerButton.CANDLE_LIGHTING in activeAt(Date(cl.time + 61 * 60_000)))
    }

    @Test
    fun birchotHashacharRunsFromDawnToSofZmanShema() {
        val day = at(2026, Calendar.OCTOBER, 21, 12)
        val c = cal(day)
        assertTrue(PrayerButton.BIRCHOT_HASHACHAR in activeAt(Date(c.alosHashachar.time + 60_000)))
        assertTrue(PrayerButton.BIRCHOT_HASHACHAR in activeAt(Date(c.sofZmanShmaGRA.time - 60_000)))
        assertFalse(PrayerButton.BIRCHOT_HASHACHAR in activeAt(Date(c.alosHashachar.time - 60_000)))
        assertFalse(PrayerButton.BIRCHOT_HASHACHAR in activeAt(Date(c.sofZmanShmaGRA.time + 60_000)))
    }

    @Test
    fun shemaAlHamitaRunsFromNightfallPastMidnightToDawn() {
        val c = cal(at(2026, Calendar.OCTOBER, 21, 12))
        val nextDawn = cal(at(2026, Calendar.OCTOBER, 22, 12)).alosHashachar
        assertFalse(PrayerButton.SHEMA_AL_HAMITA in activeAt(Date(c.tzais.time - 60_000)))
        assertTrue(PrayerButton.SHEMA_AL_HAMITA in activeAt(Date(c.tzais.time + 60_000)))
        assertTrue("after midnight", PrayerButton.SHEMA_AL_HAMITA in activeAt(at(2026, Calendar.OCTOBER, 22, 2)))
        assertFalse(PrayerButton.SHEMA_AL_HAMITA in activeAt(Date(nextDawn.time + 60_000)))
    }

    @Test
    fun disabledButtonsNeverShow() {
        val night = at(2026, Calendar.OCTOBER, 21, 23)
        assertTrue(PrayerButton.SHEMA_AL_HAMITA in activeAt(night))
        assertTrue(PrayerButton.ARVIT in activeAt(night))
        assertTrue(status(night, all - PrayerButton.SHEMA_AL_HAMITA).active.none { it.button == PrayerButton.SHEMA_AL_HAMITA })
        assertTrue(status(night, emptySet()).active.isEmpty())
        assertNotNull(status(night).nextChange)
    }

    @Test
    fun everyButtonHasRefsFromItsOwnCustom() {
        for (n in Nusach.values()) for (b in PrayerButton.values()) for (k in CandleKind.values()) {
            val refs = Tefillot.refsFor(b, n, k)
            assertTrue("$n $b", refs.isNotEmpty() && refs.none { it.contains(Tefillot.REF_SEPARATOR) })
        }
        assertTrue(Tefillot.refsFor(PrayerButton.HAVDALAH, Nusach.SEFARD, null).all { it.startsWith("Siddur Sefard") })
        assertTrue(Tefillot.refsFor(PrayerButton.SHEMA_AL_HAMITA, Nusach.EDOT_HAMIZRACH, null).all { it.startsWith("Siddur Edot HaMizrach") })
        // Morning blessings must reach Birchot HaTorah in every custom (Edot HaMizrach's whole
        // "Preparatory Prayers" group ends with its Torah Blessings section).
        for (n in Nusach.values()) {
            val refs = Tefillot.refsFor(PrayerButton.BIRCHOT_HASHACHAR, n, null)
            assertTrue("$n includes the Torah blessings",
                refs.any { it.contains("Torah") } || refs.last() == SiddurIndex.ALL_UNDER + "Siddur Edot HaMizrach, Preparatory Prayers" ||
                    // Chabad's Torah blessings are paragraphs 27-31 of its Morning Blessings section.
                    refs.last() == "Weekday Siddur Chabad, Shacharit, Morning Blessings 1-31")
        }
    }

    @Test
    fun servicesUseTheWidestTimes() {
        val c = cal(at(2026, Calendar.OCTOBER, 21, 12))     // Wednesday
        val nextDawn = cal(at(2026, Calendar.OCTOBER, 22, 12)).alosHashachar
        fun on(b: PrayerButton, t: Date) = b in activeAt(t)
        val min = 60_000L
        // Shacharit: alot hashachar .. chatzot
        assertTrue(on(PrayerButton.SHACHARIT, Date(c.alosHashachar.time + min)))
        assertTrue(on(PrayerButton.SHACHARIT, Date(c.chatzos.time - min)))
        assertFalse(on(PrayerButton.SHACHARIT, Date(c.chatzos.time + min)))
        // Mincha: mincha gedola .. tzet
        assertFalse(on(PrayerButton.MINCHA, Date(c.minchaGedola.time - min)))
        assertTrue(on(PrayerButton.MINCHA, Date(c.minchaGedola.time + min)))
        assertFalse(on(PrayerButton.MINCHA, Date(c.tzais.time + min)))
        // Arvit: plag .. next alot, across midnight
        assertFalse(on(PrayerButton.ARVIT, Date(c.plagHamincha.time - min)))
        assertTrue(on(PrayerButton.ARVIT, Date(c.plagHamincha.time + min)))
        assertTrue(on(PrayerButton.ARVIT, at(2026, Calendar.OCTOBER, 22, 3)))
        assertFalse(on(PrayerButton.ARVIT, Date(nextDawn.time + min)))
    }

    @Test
    fun shabbatPicksTheRightServices() {
        val friday = cal(at(2026, Calendar.OCTOBER, 23, 12))
        val saturday = cal(at(2026, Calendar.OCTOBER, 24, 12))
        val min = 60_000L
        fun window(b: PrayerButton, t: Date) = status(t).active.first { it.button == b }
        // Friday after plag: Arvit is the Shabbat service; Friday Mincha is Erev Shabbat.
        assertEquals(ServiceDay.SHABBAT, window(PrayerButton.ARVIT, Date(friday.plagHamincha.time + min)).serviceDay)
        assertEquals(ServiceDay.EREV_SHABBAT, window(PrayerButton.MINCHA, Date(friday.plagHamincha.time + min)).serviceDay)
        // Shabbat day: Shacharit and Mincha are the Shabbat services.
        assertEquals(ServiceDay.SHABBAT, window(PrayerButton.SHACHARIT, Date(saturday.chatzos.time - 2 * 3_600_000)).serviceDay)
        assertEquals(ServiceDay.SHABBAT, window(PrayerButton.MINCHA, Date(saturday.plagHamincha.time + min)).serviceDay)
        // Saturday: no weekday Arvit before nightfall; after it, the weekday service.
        assertFalse(PrayerButton.ARVIT in activeAt(Date(saturday.plagHamincha.time + min)))
        assertEquals(ServiceDay.WEEKDAY, window(PrayerButton.ARVIT, Date(saturday.tzais.time + min)).serviceDay)
    }

    @Test
    fun serviceRefsComeFromTheChosenSiddur() {
        for (n in Nusach.values()) for (b in listOf(PrayerButton.SHACHARIT, PrayerButton.MINCHA, PrayerButton.ARVIT))
            for (d in ServiceDay.values()) {
                val refs = Tefillot.refsFor(b, n, null, d)
                // Each part is a whole-service spec or a plain (possibly partial) section ref.
                assertTrue("$n $b $d", refs.isNotEmpty() && refs.all { it.startsWith(SiddurIndex.ALL_UNDER) || it.startsWith("Siddur ") ||
                    it.startsWith("Weekday Siddur Chabad") || it.startsWith(WikisourceText.PREFIX) })
            }
        assertTrue(Tefillot.refsFor(PrayerButton.ARVIT, Nusach.ASHKENAZ, null, ServiceDay.SHABBAT).any { it.contains("Kabbalat Shabbat") })
        assertTrue(Tefillot.refsFor(PrayerButton.MINCHA, Nusach.SEFARD, null, ServiceDay.EREV_SHABBAT).single().contains("Shabbat Eve Mincha"))
    }

    @Test
    fun indexLeavesKeepOrderAndPath() {
        val json = """{"schema":{"title":"Siddur X","nodes":[
            {"title":"Weekday","nodes":[
                {"title":"Shacharit","nodes":[{"title":"Modeh Ani"},{"title":"Amidah","nodes":[{"title":""},{"title":"Kedusha"}]}]},
                {"title":"Maariv","nodes":[{"title":"Shema"}]}]},
            {"title":"Shabbat Candle Lighting"}]}}"""
        assertEquals(
            listOf("Siddur X, Weekday, Shacharit, Modeh Ani", "Siddur X, Weekday, Shacharit, Amidah",
                "Siddur X, Weekday, Shacharit, Amidah, Kedusha"),
            SiddurIndex.leaves(json, "Siddur X, Weekday, Shacharit")
        )
        assertEquals(listOf("Siddur X, Shabbat Candle Lighting"), SiddurIndex.leaves(json, "Siddur X, Shabbat Candle Lighting"))
        assertTrue("prefix must match whole titles", SiddurIndex.leaves(json, "Siddur X, Week").isEmpty())
    }

    @Test
    fun morningBlessingsRunFromModehAniThroughBirkatKohanim() {
        val ash = Tefillot.refsFor(PrayerButton.BIRCHOT_HASHACHAR, Nusach.ASHKENAZ, null)
        assertTrue(ash.first().endsWith("Modeh Ani"))
        assertEquals("Siddur Ashkenaz, Weekday, Shacharit, Preparatory Prayers, Torah Study 1", ash.last())
        // Shacharit picks up exactly where that left off: Eilu Devarim, then the rest of the service.
        val sh = Tefillot.refsFor(PrayerButton.SHACHARIT, Nusach.ASHKENAZ, null, ServiceDay.WEEKDAY)
        assertEquals("Siddur Ashkenaz, Weekday, Shacharit, Preparatory Prayers, Torah Study 2-3", sh.first())
        assertTrue(sh[1].startsWith(SiddurIndex.ALL_UNDER) && sh[1].contains(SiddurIndex.AFTER + "Siddur Ashkenaz, Weekday, Shacharit, Preparatory Prayers, Torah Study"))
        val sef = Tefillot.refsFor(PrayerButton.BIRCHOT_HASHACHAR, Nusach.SEFARD, null)
        assertTrue(sef.first().contains("Upon Arising") && sef.last().endsWith("Blessings on Torah 1-6"))
        assertEquals("Siddur Sefard, Weekday Shacharit, Blessings on Torah 7-26",
            Tefillot.refsFor(PrayerButton.SHACHARIT, Nusach.SEFARD, null, ServiceDay.WEEKDAY).first())
        for (n in Nusach.values()) {
            val specs = Tefillot.allPrayerSpecs(n)
            assertTrue("$n has prefetch specs", specs.size >= 10)
            assertEquals("no duplicates", specs.size, specs.distinct().size)
        }
    }

    @Test
    fun specsSelectSectionsAfterALeaf() {
        val json = """{"schema":{"title":"S","nodes":[{"title":"Weekday","nodes":[{"title":"A"},{"title":"B"},{"title":"C"}]}]}}"""
        assertEquals(listOf("S, Weekday, C"), SiddurIndex.leaves(json, "S, Weekday", after = "S, Weekday, B"))
        assertEquals(listOf("S, Weekday, A", "S, Weekday, B", "S, Weekday, C"), SiddurIndex.leaves(json, "S, Weekday", after = "S, Weekday, Nope"))
        assertEquals("S, Weekday" to "S, Weekday, B", SiddurIndex.parseSpec("@S, Weekday>>S, Weekday, B"))
        assertEquals("S, Weekday" to null, SiddurIndex.parseSpec("@S, Weekday"))
    }

    @Test
    fun sectionTitlesDropParagraphRanges() {
        assertEquals(SectionTitle("Torah Study", "לימוד תורה"),
            SefariaRefs.sectionTitle("Siddur Ashkenaz, Weekday, Shacharit, Preparatory Prayers, Torah Study 2-3", "סידור אשכנז, ימי חול, תפילת שחרית, הכנה לתפילה, לימוד תורה ב׳-ג׳"))
        assertEquals(SectionTitle("Modeh Ani", "מודה אני"),
            SefariaRefs.sectionTitle("Siddur Ashkenaz, Weekday, Shacharit, Preparatory Prayers, Modeh Ani", "סידור אשכנז, ימי חול, תפילת שחרית, הכנה לתפילה, מודה אני"))
        assertEquals(SectionTitle("Havdalah", ""), SefariaRefs.sectionTitle("Siddur Ashkenaz, Shabbat, Havdalah", ""))
    }

    @Test
    fun ashkenazSectionsMergeIntoTheServiceParts() {
        val p = "Siddur Ashkenaz, Weekday, Shacharit, Pesukei Dezimra, "
        val refs = listOf(
            "Other, Unknown A",                       // outside any part: stays alone
            p + "Introductory Psalm", p + "Ashrei", p + "Psalm 146", p + "Psalm 150",
            "Siddur Ashkenaz, Weekday, Shacharit, Blessings of the Shema, Barchu",
            "Siddur Ashkenaz, Weekday, Shacharit, Blessings of the Shema, Shema"
        )
        val parts = PrayerSections.group(refs)
        assertEquals(listOf(0..0, 1..4, 5..6), parts.map { it.indices })
        assertEquals(null, parts[0].title)
        assertEquals("פסוקי דזמרה", parts[1].title?.he)
        assertEquals("Shema and Its Blessings", parts[2].title?.en)
        assertTrue(PrayerSections.group(emptyList()).isEmpty())
    }

    @Test
    fun specsCanStopBeforeALeaf() {
        val json = """{"schema":{"title":"S","nodes":[{"title":"M","nodes":[{"title":"A"},{"title":"B"},{"title":"C"}]}]}}"""
        val s = SiddurIndex.parse("@S, M<<S, M, B")
        assertEquals(SiddurIndex.Spec("S, M", null, "S, M, B"), s)
        assertEquals(listOf("S, M, A"), SiddurIndex.leaves(json, s.path, s.after, s.before))
        assertTrue(Tefillot.refsFor(PrayerButton.ARVIT, Nusach.ASHKENAZ, null, ServiceDay.WEEKDAY).single().endsWith("Birkat HaLevana"))
    }

    @Test
    fun chabadFollowsTorahOrWithSefardForShabbatDay() {
        val bh = Tefillot.refsFor(PrayerButton.BIRCHOT_HASHACHAR, Nusach.CHABAD, null)
        assertEquals("Weekday Siddur Chabad, Shacharit, Morning Blessings 1-31", bh.last())
        assertEquals("Weekday Siddur Chabad, Shacharit, Morning Blessings 32",
            Tefillot.refsFor(PrayerButton.SHACHARIT, Nusach.CHABAD, null, ServiceDay.WEEKDAY).first())
        // Friday night comes from Torah Or on Wikisource; Friday Mincha adds Hodu, then weekday Mincha minus Tachanun.
        val fridayNight = Tefillot.refsFor(PrayerButton.ARVIT, Nusach.CHABAD, null, ServiceDay.SHABBAT)
        assertTrue(fridayNight.all { it.startsWith(WikisourceText.PREFIX) })
        val fridayMincha = Tefillot.refsFor(PrayerButton.MINCHA, Nusach.CHABAD, null, ServiceDay.EREV_SHABBAT)
        assertTrue(fridayMincha.first().startsWith(WikisourceText.PREFIX))
        assertTrue(fridayMincha[1].endsWith(SiddurIndex.BEFORE + "Weekday Siddur Chabad, Mincha, Tachanun"))
        // Shabbat day and Havdalah fall back to Nusach Sefard.
        assertEquals(Tefillot.refsFor(PrayerButton.SHACHARIT, Nusach.SEFARD, null, ServiceDay.SHABBAT),
            Tefillot.refsFor(PrayerButton.SHACHARIT, Nusach.CHABAD, null, ServiceDay.SHABBAT))
        assertEquals(Tefillot.refsFor(PrayerButton.HAVDALAH, Nusach.SEFARD, null),
            Tefillot.refsFor(PrayerButton.HAVDALAH, Nusach.CHABAD, null))
    }

    @Test
    fun wikisourceSectionsStopAtTheNextPeerHeading() {
        val extract = """
            intro credit line
            == מנחה לערב שבת ==
            מזמור ק"ז
            הוֹדוּ לַײָ כִּי טוֹב
            == מעריב לשבת ויום טוב ==
            שִׁיר הַמַּעֲלוֹת
            === קריאת שמע עם ברכותיה ===
            בָּרְכוּ אֶת יְיָ
            ==== קדיש שלם ====
            מַגִּיד מֵרֵאשִׁית אַחֲרִית2 וְ
            == אחר ==
            other
        """.trimIndent()
        assertEquals(listOf("מזמור ק\"ז", "הוֹדוּ לַײָ כִּי טוֹב"), WikisourceText.section(extract, "מנחה לערב שבת"))
        val maariv = WikisourceText.section(extract, "מעריב לשבת ויום טוב")
        assertEquals(listOf("שִׁיר הַמַּעֲלוֹת", "קריאת שמע עם ברכותיה", "בָּרְכוּ אֶת יְיָ", "קדיש שלם", "מַגִּיד מֵרֵאשִׁית אַחֲרִית וְ"), maariv)
        val ref = WikisourceText.ref("סידור תורה אור/קבלת שבת", "מנחה לערב שבת")
        assertEquals("סידור תורה אור/קבלת שבת", WikisourceText.page(ref))
        assertEquals(SectionTitle("מנחה לערב שבת", "מנחה לערב שבת"), SefariaRefs.sectionTitle(ref, ""))
        assertEquals("abc", WikisourceText.extract("""{"query":{"pages":[{"title":"x","extract":"abc"}]}}"""))
    }

    @Test
    fun longChabadSectionsSplitIntoParts() {
        fun v(he: String) = Verse(0, he, "")
        val maariv = "Weekday Siddur Chabad, Maariv"
        val units = PrayerSections.units(listOf(maariv), listOf(listOf(
            v("וְהוּא רַחוּם"), v("בָּרְכוּ"), v("אֲדֹנָי, שְׂפָתַי תִּפְתָּח"), v("בָּרוּךְ"),
            v("לְמוֹצָאֵי שַׁבָּת"), v("וִיהִי נֹעַם"), v("עָלֵינוּ לְשַׁבֵּחַ"), v("וְעַל כֵּן")
        )))
        assertEquals(listOf("קריאת שמע וברכותיה", "עמידה", "מוצאי שבת", "עלינו"), units.map { it.title?.he })
        assertEquals(listOf(2, 2, 2, 2), units.map { it.verses.size })

        // The second ויכלו (after the Amidah) starts a part; the first, inside it, does not.
        val shabbat = WikisourceText.ref(WikisourceText.TORAH_OR_SHABBAT_EVE, "מעריב לשבת ויום טוב")
        val fri = PrayerSections.units(listOf(shabbat), listOf(listOf(
            v("ברכו"), v("תפילת העמידה"), v("אבות"), v("וַיְכֻלּוּ הַשָּׁמַיִם"), v("שלום"),
            v("וַיְכֻלּוּ הַשָּׁמַיִם"), v("מגן אבות"), v("מזמור כ\"ג"), v("עלינו")
        )))
        assertEquals(listOf("קריאת שמע וברכותיה", "עמידה", "ויכולו · מגן אבות", "מזמור לדוד · עלינו"), fri.map { it.title?.he })
        assertEquals(listOf(1, 4, 2, 2), fri.map { it.verses.size })

        // A section without rules is one part with its own heading.
        val plain = PrayerSections.units(listOf("Other, Thing"), listOf(listOf(v("a"), v("b"))))
        assertEquals(1, plain.size); assertEquals(null, plain[0].title)
    }

    private fun w(b: PrayerButton) = PrayerWindows.Window(b, Date(0), Date(1))

    private fun windows(day: Date) =
        PrayerWindows.windowsFor(day, lat, lng, tz, false, 18, HavdalahOpinion.STANDARD_8_5)

    @Test
    fun fridayNightShowsKiddushOverArvitAndShema() {
        val active = listOf(w(CANDLE_LIGHTING), w(ARVIT), w(SHEMA_AL_HAMITA), w(KIDDUSH))
        assertEquals(listOf(CANDLE_LIGHTING, KIDDUSH, ARVIT), PrayerWindows.shown(active).map { it.button })
    }

    @Test
    fun shownArePickedByPriorityButListedInDayOrder() {
        // Weekday morning reads "Birchot HaShachar · Shacharit".
        assertEquals(listOf(BIRCHOT_HASHACHAR, SHACHARIT),
            PrayerWindows.shown(listOf(w(BIRCHOT_HASHACHAR), w(SHACHARIT))).map { it.button })
        assertEquals(listOf(HAVDALAH, ARVIT, SHEMA_AL_HAMITA),
            PrayerWindows.shown(listOf(w(ARVIT), w(SHEMA_AL_HAMITA), w(HAVDALAH))).map { it.button })
        // Birchot HaShachar loses on priority; the rest are in day order.
        assertEquals(listOf(SHACHARIT, MINCHA, KIDDUSH),
            PrayerWindows.shown(listOf(w(SHACHARIT), w(MINCHA), w(KIDDUSH), w(BIRCHOT_HASHACHAR))).map { it.button })
        assertTrue(PrayerWindows.shown(emptyList()).isEmpty())
    }

    @Test
    fun kiddushWindowsOnShabbat() {
        val friday = at(2026, Calendar.DECEMBER, 11, 12)
        val fri = windows(friday).filter { it.button == KIDDUSH }
        assertEquals(1, fri.size)
        assertEquals(TableText.KIDDUSH_EVENING, fri[0].kiddushKind)
        assertEquals(ShabbatTimes.calculate(friday, lat, lng, timeZone = tz).candleLighting, fri[0].start)
        assertEquals(Date(cal(friday).tzais.time + 3 * 3_600_000L), fri[0].end)

        val saturday = at(2026, Calendar.DECEMBER, 12, 12)
        val sat = windows(saturday).filter { it.button == KIDDUSH }
        assertEquals(1, sat.size)   // no evening window when Shabbat ends
        assertEquals(TableText.KIDDUSH_DAY, sat[0].kiddushKind)
        val c = cal(saturday)
        assertEquals(Date(c.sunrise.time + 3 * 3_600_000L), sat[0].start)
        assertEquals(c.minchaGedola, sat[0].end)

        // Through status: Friday night shows Kiddush, Shabbat morning too.
        assertTrue(KIDDUSH in activeAt(at(2026, Calendar.DECEMBER, 11, 19)))
        assertEquals(TableText.KIDDUSH_DAY,
            status(Date(c.sunrise.time + 3 * 3_600_000L + 60_000)).active.first { it.button == KIDDUSH }.kiddushKind)
    }

    @Test
    fun secondNightOfYomTovOpensAtNightfall() {
        // Diaspora Pesach: Thursday 2027-04-22 is the first day; its evening is the second Seder.
        val day1 = at(2027, Calendar.APRIL, 22, 12)
        val k = windows(day1).filter { it.button == KIDDUSH }
        val evening = k.first { it.kiddushKind == TableText.KIDDUSH_YOM_TOV_EVENING }
        val nightfall = ShabbatTimes.calculate(day1, lat, lng, timeZone = tz).candleLighting!!
        assertEquals(nightfall, evening.start)
        assertTrue(evening.start.after(cal(day1).sunset))
        assertEquals(Date(cal(day1).tzais.time + 3 * 3_600_000L), evening.end)
        assertTrue(k.any { it.kiddushKind == TableText.KIDDUSH_YOM_TOV_DAY })
        // The day before (Erev Pesach) opens at candle lighting with the Yom Tov text.
        val erev = at(2027, Calendar.APRIL, 21, 12)
        val first = windows(erev).single { it.button == KIDDUSH }
        assertEquals(TableText.KIDDUSH_YOM_TOV_EVENING, first.kiddushKind)
        assertEquals(ShabbatTimes.calculate(erev, lat, lng, timeZone = tz).candleLighting, first.start)
        // Friday 2027-04-23 is Yom Tov going into Shabbat: day Kiddush for Yom Tov, evening for Shabbat.
        val fri = windows(at(2027, Calendar.APRIL, 23, 12)).filter { it.button == KIDDUSH }.map { it.kiddushKind }.toSet()
        assertEquals(setOf(TableText.KIDDUSH_YOM_TOV_DAY, TableText.KIDDUSH_EVENING), fri)
    }

    @Test
    fun shabbatIntoYomTovOpensAtNightfall() {
        // Sat 2026-09-12 is Shabbat and the first day of Rosh Hashana; that night is the second.
        val sat = at(2026, Calendar.SEPTEMBER, 12, 12)
        val tomorrow = JewishCalendar(at(2026, Calendar.SEPTEMBER, 13, 12)).apply { inIsrael = false }
        assertEquals(JewishCalendar.ROSH_HASHANA, tomorrow.yomTovIndex)
        val evening = windows(sat).single { it.button == KIDDUSH && it.kiddushKind == TableText.KIDDUSH_ROSH_HASHANAH_EVENING }
        val nightfall = ShabbatTimes.calculate(sat, lat, lng, timeZone = tz).candleLighting!!
        assertEquals(nightfall, evening.start)
        assertTrue(evening.start.after(cal(sat).sunset))
        assertFalse(KIDDUSH in activeAt(Date(cal(sat).sunset.time + 60_000)))
        assertTrue(KIDDUSH in activeAt(Date(nightfall.time + 60_000)))
        // Its day Kiddush is Yom Tov's (which carries the Shabbat inserts), not Shabbat's.
        assertEquals(listOf(TableText.KIDDUSH_YOM_TOV_DAY),
            windows(sat).filter { it.button == KIDDUSH && it.start.before(cal(sat).sunset) }.map { it.kiddushKind })
    }

    @Test
    fun fridayIntoYomTovUsesTheYomTovKiddush() {
        // Fri 2026-09-11: Rosh Hashana's first night is also Shabbat.
        val rhEve = at(2026, Calendar.SEPTEMBER, 11, 12)
        assertEquals(listOf(TableText.KIDDUSH_ROSH_HASHANAH_EVENING),
            windows(rhEve).filter { it.button == KIDDUSH }.map { it.kiddushKind })
        // Fri 2027-06-11 is the first day of Shavuot; its night, the second, is also Shabbat.
        val shavuotEve = at(2027, Calendar.JUNE, 11, 12)
        assertEquals(JewishCalendar.SHAVUOS,
            JewishCalendar(at(2027, Calendar.JUNE, 12, 12)).apply { inIsrael = false }.yomTovIndex)
        assertEquals(listOf(TableText.KIDDUSH_YOM_TOV_DAY, TableText.KIDDUSH_YOM_TOV_EVENING),
            windows(shavuotEve).filter { it.button == KIDDUSH }.sortedBy { it.start }.map { it.kiddushKind })
    }

    @Test
    fun everyButtonHasAPriority() {
        assertEquals(PrayerButton.values().toSet(), PrayerWindows.PRIORITY.toSet())
        assertEquals(PrayerButton.values().size, PrayerWindows.PRIORITY.size)
    }

    @Test
    fun noKiddushOnAWeekday() {
        assertTrue(windows(at(2026, Calendar.DECEMBER, 9, 12)).none { it.button == KIDDUSH })   // Wednesday
        assertFalse(KIDDUSH in activeAt(at(2026, Calendar.DECEMBER, 9, 19)))
        // Nor on Yom Kippur or its eve (Mon 2026-09-21 is Yom Kippur).
        assertTrue(windows(at(2026, Calendar.SEPTEMBER, 20, 12)).none { it.button == KIDDUSH })
        assertTrue(windows(at(2026, Calendar.SEPTEMBER, 21, 12)).none { it.button == KIDDUSH })
    }

    @Test
    fun kiddushRefsFollowTheKind() {
        for (n in Nusach.values()) for (k in listOf(TableText.KIDDUSH_EVENING, TableText.KIDDUSH_DAY,
                TableText.KIDDUSH_YOM_TOV_EVENING, TableText.KIDDUSH_YOM_TOV_DAY, TableText.KIDDUSH_ROSH_HASHANAH_EVENING)) {
            assertEquals(Tefillot.tableRefs(k, n).refs, Tefillot.refsFor(KIDDUSH, n, null, null, k))
            assertTrue(Tefillot.allPrayerSpecs(n).containsAll(Tefillot.tableRefs(k, n).refs))
        }
        assertEquals(Tefillot.tableRefs(TableText.KIDDUSH_EVENING, Nusach.SEFARD).refs,
            Tefillot.refsFor(KIDDUSH, Nusach.SEFARD, null))
    }
}
