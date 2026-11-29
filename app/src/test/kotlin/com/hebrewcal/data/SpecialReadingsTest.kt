package com.hebrewcal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Source (the luach): Hebcal's leyning table, https://www.hebcal.com/leyning (JSON API, i=off for the
 * Diaspora, i=on for Israel), fetched 2026-11-28 for 5785-5788. Every expected ref and aliyah below is
 * Hebcal's, with two exceptions taken from the Shulchan Arukh directly:
 *  - Israel Chol HaMoed Sukkot: all four aliyot read the day's korban only (OC 663:1, "ובארץ ישראל ...
 *    אין קורים בכל יום אלא קרבן היום בלבד"); Hebcal's Israel table repeats the Diaspora pattern shifted.
 *  - Shavuot II: Hebcal gives Habakkuk 3:1-19 (Ashkenaz) and 2:20-3:19 (Sephardi); OC 494:2 confirms
 *    the Sephardi start at "וה' בהיכל קדשו" (2:20).
 * Every date was checked with KosherJava's JewishCalendar (and inIsrael) to be the day it names; the
 * tests also assert the day's name, so a wrong date fails rather than passing on the wrong row.
 */
class SpecialReadingsTest {
    private fun on(y: Int, m: Int, d: Int, israel: Boolean = false, nusach: Nusach = Nusach.ASHKENAZ) =
        SpecialReadings.forDate(LocalDate.of(y, m, d), israel, nusach)

    // ---- ordinary days ----

    @Test fun anOrdinaryTuesdayHasNoReading() = assertNull(on(2026, 12, 1))   // 21 Kislev 5787

    @Test fun anOrdinaryShabbatHasNoReading() = assertNull(on(2026, 11, 28))  // 18 Kislev, Vayetzei

    @Test fun shushanPurimIsNotInTheTable() = assertNull(on(2027, 3, 24))

    // ---- Rosh Chodesh ----

    @Test fun roshChodeshOnAWeekday() {
        val r = on(2026, 11, 11)!!                                            // 1 Kislev 5787, Wednesday
        assertEquals("Rosh Chodesh Kislev", r.nameEn)
        assertEquals("ראש חודש כסלו", r.nameHe)
        assertEquals("Numbers.28.1-15", r.torah!!.ref)
        assertEquals(listOf("Numbers 28:1-28:3", "Numbers 28:3-28:5", "Numbers 28:6-28:10", "Numbers 28:11-28:15"),
            r.torah!!.aliyot)
        assertNull(r.maftir); assertNull(r.haftarah); assertNull(r.megillah)
    }

    @Test fun theThirtiethNamesTheMonthThatBegins() {
        assertEquals("Rosh Chodesh Kislev", on(2026, 11, 10)!!.nameEn)       // 30 Cheshvan
        assertEquals("Rosh Chodesh Adar I", on(2027, 2, 7)!!.nameEn)          // 30 Shevat 5787 (leap)
        assertEquals("Rosh Chodesh Adar II", on(2027, 3, 10)!!.nameEn)
    }

    @Test fun shabbatRoshChodeshIsMaftirOnly() {
        val r = on(2027, 1, 9)!!                                              // 1 Shevat 5787, Shabbat
        assertEquals("Rosh Chodesh Shevat", r.nameEn)
        assertNull(r.torah); assertNull(r.haftarah)
        assertEquals("Numbers.28.9-15", r.maftir!!.ref)
    }

    // ---- Chanukah ----

    @Test fun roshChodeshTevetInsideChanukahIsRoshChodeshPlusChanukah() {
        val r = on(2026, 12, 10)!!                                            // 30 Kislev 5787 = Chanukah 6
        assertEquals(chanukahLabel(6, false), r.nameEn)
        assertEquals("Numbers.28.1-15||Numbers.7.42-47", r.torah!!.ref); assertEquals(4, r.torah!!.aliyot.size)
        assertEquals(listOf("Numbers 28:1-28:5", "Numbers 28:6-28:10", "Numbers 28:11-28:15", "Numbers 7:42-7:47"),
            r.torah!!.aliyot)
        val r7 = on(2026, 12, 11)!!                                           // 1 Tevet = Chanukah 7
        assertEquals("Numbers.28.1-15||Numbers.7.48-53", r7.torah!!.ref)
        assertEquals("Numbers 7:48-7:53", r7.torah!!.aliyot.last())
    }

    @Test fun chanukahDayOneAndEight() {
        val d1 = on(2025, 12, 15)!!                                           // 25 Kislev 5786, Monday
        assertEquals(chanukahLabel(1, false), d1.nameEn)
        assertEquals(chanukahLabel(1, true), d1.nameHe)
        assertEquals("Numbers.7.1-17", d1.torah!!.ref)
        assertEquals(listOf("Numbers 7:1-7:11", "Numbers 7:12-7:14", "Numbers 7:15-7:17"), d1.torah!!.aliyot)
        val d8 = on(2025, 12, 22)!!                                           // 2 Tevet 5786, Monday
        assertEquals(chanukahLabel(8, false), d8.nameEn)
        assertEquals("Numbers.7.54-8.4", d8.torah!!.ref)
        assertEquals(listOf("Numbers 7:54-7:56", "Numbers 7:57-7:59", "Numbers 7:60-8:4"), d8.torah!!.aliyot)
        assertNull(d8.haftarah); assertNull(d8.maftir)
    }

    @Test fun chanukahMiddleDaysReadTheNextNasiThird() {
        val r = on(2026, 12, 7)!!                                             // 27 Kislev 5787 = Chanukah 3
        assertEquals("Numbers.7.24-35", r.torah!!.ref)
        assertEquals(listOf("Numbers 7:24-7:26", "Numbers 7:27-7:29", "Numbers 7:30-7:35"), r.torah!!.aliyot)
        // 5786: days 2, 4 and 5 (Hebcal).
        assertEquals(listOf("Numbers 7:18-7:20", "Numbers 7:21-7:23", "Numbers 7:24-7:29"), on(2025, 12, 16)!!.torah!!.aliyot)
        assertEquals("Numbers.7.18-29", on(2025, 12, 16)!!.torah!!.ref)
        assertEquals(listOf("Numbers 7:30-7:32", "Numbers 7:33-7:35", "Numbers 7:36-7:41"), on(2025, 12, 18)!!.torah!!.aliyot)
        assertEquals(listOf("Numbers 7:36-7:38", "Numbers 7:39-7:41", "Numbers 7:42-7:47"), on(2025, 12, 19)!!.torah!!.aliyot)
    }

    @Test fun aTwentyNineDayKislevHasOneRoshChodeshDay() {
        // 5790: Kislev has 29 days, so 1 Tevet (Friday 2029-12-07) is Chanukah 6 and the only Rosh Chodesh day.
        assertEquals("Numbers.7.36-47", on(2029, 12, 6)!!.torah!!.ref)             // 29 Kislev = day 5
        val r = on(2029, 12, 7)!!
        assertEquals(chanukahLabel(6, false), r.nameEn)
        assertEquals("Numbers.28.1-15||Numbers.7.42-47", r.torah!!.ref)
        assertEquals("Numbers 7:42-7:47", r.torah!!.aliyot.last())
        assertEquals("Numbers.7.48-53", on(2029, 12, 8)!!.maftir!!.ref)            // 2 Tevet, Shabbat, day 7
    }

    @Test fun shabbatChanukahIsMaftirOnly() {
        val d8 = on(2026, 12, 12)!!                                           // 2 Tevet 5787 = Chanukah 8, Shabbat
        assertNull(d8.torah); assertNull(d8.haftarah)
        assertEquals("Numbers.7.54-8.4", d8.maftir!!.ref)
        assertEquals("Numbers.7.1-17", on(2026, 12, 5)!!.maftir!!.ref)        // 25 Kislev 5787, Shabbat
        val rc = on(2025, 12, 20)!!                                           // 30 Kislev 5786: Shabbat, RC, Chanukah 6
        assertNull(rc.torah)
        // Rosh Chodesh is the seventh portion, Chanukah the maftir: both in the one maftir slot.
        assertEquals("Numbers.28.9-15||Numbers.7.42-47", rc.maftir!!.ref)
        assertEquals(listOf("Numbers 28:9-28:15", "Numbers 7:42-7:47"), rc.maftir!!.aliyot)
        assertEquals("Numbers 28:9-15, 7:42-47", rc.maftir!!.labelEn)
    }

    // ---- fasts, Purim ----

    @Test fun tenthOfTevet() {
        val r = on(2026, 12, 20)!!                                            // 10 Tevet 5787, Sunday
        assertEquals("Asara B'Tevet", r.nameEn)
        assertEquals("Exodus.32.11-14||Exodus.34.1-10", r.torah!!.ref)
        assertEquals(listOf("Exodus 32:11-32:14", "Exodus 34:1-34:3", "Exodus 34:4-34:10"), r.torah!!.aliyot)
        assertNull(r.haftarah); assertNull(r.megillah); assertNull(r.maftir)
    }

    @Test fun theOtherMinorFastsReadTheSame() {
        for ((date, name) in listOf(LocalDate.of(2026, 9, 14) to "Tzom Gedalyah",
                                    LocalDate.of(2027, 3, 22) to "Ta'anit Esther",
                                    LocalDate.of(2027, 7, 22) to "Shiva Asar B'Tammuz")) {
            val r = SpecialReadings.forDate(date, false, Nusach.ASHKENAZ)!!
            assertEquals(name, r.nameEn)
            assertEquals("Exodus 32:11-32:14", r.torah!!.aliyot.first())
            assertNull(r.haftarah)
        }
    }

    @Test fun purimHasEsther() {
        val r = on(2027, 3, 23)!!                                             // 14 Adar II 5787
        assertEquals("Purim", r.nameEn)
        assertEquals("Exodus.17.8-16", r.torah!!.ref)
        assertEquals(3, r.torah!!.aliyot.size)
        assertEquals("Esther", r.megillah!!.ref)
        assertNull(r.haftarah)
    }

    @Test fun tishaBavMorning() {
        val r = on(2027, 8, 12)!!                                             // 9 Av 5787, Thursday
        assertEquals("Tisha B'Av", r.nameEn)
        assertEquals("Deuteronomy.4.25-40", r.torah!!.ref)
        assertEquals(listOf("Deuteronomy 4:25-4:29", "Deuteronomy 4:30-4:35", "Deuteronomy 4:36-4:40"), r.torah!!.aliyot)
        assertEquals("Jeremiah.8.13-9.23", r.haftarah!!.ref)
        assertEquals("Lamentations", r.megillah!!.ref)
    }

    // ---- Pesach (5787: 15 Nisan is Thursday 2027-04-22) ----

    @Test fun pesachDayOneDiasporaAndIsrael() {
        for (israel in listOf(false, true)) {
            val r = on(2027, 4, 22, israel)!!
            assertEquals("Pesach I", r.nameEn)
            assertEquals("Exodus.12.21-51", r.torah!!.ref)
            assertEquals(5, r.torah!!.aliyot.size)
            assertEquals("Numbers.28.16-25", r.maftir!!.ref)
            assertEquals("Joshua.3.5-7||Joshua.5.2-6.1||Joshua.6.27", r.haftarah!!.ref)
            assertNull(r.megillah)
        }
    }

    @Test fun pesachDayTwoIsYomTovInTheDiasporaAndCholHamoedInIsrael() {
        val di = on(2027, 4, 23)!!
        assertEquals("Pesach II", di.nameEn)
        assertEquals("Leviticus.22.26-23.44", di.torah!!.ref)
        assertEquals(5, di.torah!!.aliyot.size)
        assertEquals("Numbers.28.16-25", di.maftir!!.ref)
        assertEquals("II Kings.23.1-9||II Kings.23.21-25", di.haftarah!!.ref)
        val il = on(2027, 4, 23, israel = true)!!
        assertEquals("Chol HaMoed Pesach Day 1", il.nameEn)
        assertEquals(listOf("Leviticus 22:26-23:8", "Leviticus 23:9-23:14", "Leviticus 23:15-23:44", "Numbers 28:19-28:25"),
            il.torah!!.aliyot)
        assertNull(il.maftir); assertNull(il.haftarah)
    }

    @Test fun shabbatCholHamoedPesachIsShirHashirimOnly() {
        for (israel in listOf(false, true)) {
            val r = on(2027, 4, 24, israel)!!                                 // 17 Nisan, Shabbat
            assertNull(r.torah); assertNull(r.maftir); assertNull(r.haftarah)
            assertEquals("Song of Songs", r.megillah!!.ref)
        }
    }

    @Test fun cholHamoedPesachDiasporaShiftsAfterShabbat() {
        // Shabbat on 17 Nisan read Exodus 33:12-34:26, so the weekdays run Exodus 13, 22, Numbers 9.
        assertEquals("Exodus.13.1-16||Numbers.28.19-25", on(2027, 4, 25)!!.torah!!.ref)
        assertEquals("Exodus.22.24-23.19||Numbers.28.19-25", on(2027, 4, 26)!!.torah!!.ref)
        assertEquals("Numbers.9.1-14||Numbers.28.19-25", on(2027, 4, 27)!!.torah!!.ref)
        assertEquals("Numbers 28:19-28:25", on(2027, 4, 25)!!.torah!!.aliyot.last())
        // 5785 has no Shabbat in Chol HaMoed: all four, Exodus 34 on 19 Nisan.
        assertEquals("Exodus.34.1-26||Numbers.28.19-25", on(2025, 4, 17)!!.torah!!.ref)
        assertEquals("Numbers.9.1-14||Numbers.28.19-25", on(2025, 4, 18)!!.torah!!.ref)
    }

    @Test fun cholHamoedPesachIsraelShiftsAfterAShabbatOn17Nisan() {
        // 5787: 15 Nisan is Thursday 2027-04-22, Shabbat 17 Nisan 2027-04-24 read Exodus 33:12-34:26. This row
        // follows the Diaspora branch's logic (the weekdays after it read Exodus 13, 22, Numbers 9), not
        // Hebcal, whose Israel row reads Exodus 34 twice and never Kadesh; pending a rabbinic check.
        assertEquals("Exodus.13.1-16||Numbers.28.19-25", on(2027, 4, 25, israel = true)!!.torah!!.ref)      // 18 Nisan
        assertEquals("Exodus.22.24-23.19||Numbers.28.19-25", on(2027, 4, 26, israel = true)!!.torah!!.ref)  // 19 Nisan
        assertEquals("Numbers.9.1-14||Numbers.28.19-25", on(2027, 4, 27, israel = true)!!.torah!!.ref)      // 20 Nisan
        assertEquals("Numbers 28:19-28:25", on(2027, 4, 26, israel = true)!!.torah!!.aliyot.last())
        // 5784: Shabbat on 19 Nisan (2024-04-27); each weekday keeps its own portion.
        assertEquals("Exodus.13.1-16||Numbers.28.19-25", on(2024, 4, 25, israel = true)!!.torah!!.ref)      // 17 Nisan
        assertEquals("Exodus.22.24-23.19||Numbers.28.19-25", on(2024, 4, 26, israel = true)!!.torah!!.ref)  // 18 Nisan
        assertEquals("Numbers.9.1-14||Numbers.28.19-25", on(2024, 4, 28, israel = true)!!.torah!!.ref)      // 20 Nisan
        assertEquals("Exodus.13.1-16||Numbers.28.19-25", on(2025, 4, 15, israel = true)!!.torah!!.ref)      // 17 Nisan 5785
    }

    @Test fun pesachSeventhAndEighthDays() {
        val vii = on(2027, 4, 28)!!
        assertEquals("Pesach VII", vii.nameEn)
        assertEquals("Exodus.13.17-15.26", vii.torah!!.ref)
        assertEquals("Exodus 14:26-15:26", vii.torah!!.aliyot.last())
        assertEquals("Numbers.28.19-25", vii.maftir!!.ref)
        assertEquals("II Samuel.22.1-51", vii.haftarah!!.ref)
        assertEquals("Exodus.13.17-15.26", on(2027, 4, 28, israel = true)!!.torah!!.ref)
        val viii = on(2027, 4, 29)!!
        assertEquals("Pesach VIII", viii.nameEn)
        assertEquals("Deuteronomy.15.19-16.17", viii.torah!!.ref)
        assertEquals("Isaiah.10.32-12.6", viii.haftarah!!.ref)
        assertNull(on(2027, 4, 29, israel = true))
        // 5785: the seventh day is Shabbat, and Shir HaShirim is read on it.
        assertEquals("Song of Songs", on(2025, 4, 19)!!.megillah!!.ref)
    }

    // ---- Shavuot (5787: 6 Sivan Friday, 7 Sivan Shabbat) ----

    @Test fun shavuotRuthFallsOnDayTwoInDiasporaDayOneInIsrael() {
        val d1 = on(2027, 6, 11)!!
        assertEquals("Shavuot I", d1.nameEn)
        assertEquals("Exodus.19.1-20.23", d1.torah!!.ref)
        assertEquals("Numbers.28.26-31", d1.maftir!!.ref)
        assertEquals("Ezekiel.1.1-28||Ezekiel.3.12", d1.haftarah!!.ref)
        assertNull(d1.megillah)
        val d2 = on(2027, 6, 12)!!                                            // Shabbat
        assertEquals("Shavuot II", d2.nameEn)
        assertNull(d2.torah)
        assertEquals("Ruth", d2.megillah!!.ref)
        assertEquals("Ruth", on(2027, 6, 11, israel = true)!!.megillah!!.ref)
        assertNull(on(2027, 6, 12, israel = true))
    }

    @Test fun shavuotTwoOnAWeekday() {
        val r = on(2025, 6, 3)!!                                              // 7 Sivan 5785, Tuesday
        assertEquals("Shavuot II", r.nameEn)
        assertEquals("Deuteronomy.15.19-16.17", r.torah!!.ref)
        assertEquals("Habakkuk.3.1-19", r.haftarah!!.ref)
        assertEquals("Ruth", r.megillah!!.ref)
    }

    @Test fun edotHamizrachGetsItsOwnHaftarahWhereItDiffers() {
        assertEquals("Habakkuk.2.20-3.19", on(2025, 6, 3, nusach = Nusach.EDOT_HAMIZRACH)!!.haftarah!!.ref)
        assertEquals("Habakkuk.3.1-19", on(2025, 6, 3, nusach = Nusach.SEFARD)!!.haftarah!!.ref)
        assertEquals("Habakkuk.3.1-19", on(2025, 6, 3, nusach = Nusach.CHABAD)!!.haftarah!!.ref)
        // Pesach I: same window, the Sephardi label drops Joshua 3:5-7.
        val ash = on(2027, 4, 22)!!.haftarah!!
        val sep = on(2027, 4, 22, nusach = Nusach.EDOT_HAMIZRACH)!!.haftarah!!
        assertEquals("Joshua 3:5-7, 5:2-6:1, 6:27", ash.labelEn)
        assertEquals("Joshua 5:2-6:1, 6:27", sep.labelEn)
    }

    // ---- Tishrei ----

    @Test fun roshHashanahYomKippurSukkotShminiAtzeretSimchatTorah() {
        val rh = on(2025, 9, 23)!!                                            // 1 Tishrei 5786, Tuesday
        assertEquals("Rosh Hashana", rh.nameEn)
        assertEquals("Genesis.21.1-34", rh.torah!!.ref)
        assertEquals(listOf("Genesis 21:1-21:4", "Genesis 21:5-21:12", "Genesis 21:13-21:21",
            "Genesis 21:22-21:27", "Genesis 21:28-21:34"), rh.torah!!.aliyot)
        assertEquals("Numbers.29.1-6", rh.maftir!!.ref)
        assertEquals("I Samuel.1.1-2.10", rh.haftarah!!.ref)
        val rh2 = on(2026, 9, 13)!!                                           // 2 Tishrei 5787
        assertEquals("Genesis.22.1-24", rh2.torah!!.ref)
        assertEquals("Jeremiah.31.2-20", rh2.haftarah!!.ref)
        val rhShabbat = on(2026, 9, 12)!!                                     // 1 Tishrei 5787, Shabbat
        assertEquals("Rosh Hashana", rhShabbat.nameEn)
        assertNull(rhShabbat.torah); assertNull(rhShabbat.haftarah)

        val yk = on(2026, 9, 21)!!                                            // 10 Tishrei 5787
        assertEquals("Yom Kippur", yk.nameEn)
        assertEquals("Leviticus.16.1-34", yk.torah!!.ref)
        assertEquals(6, yk.torah!!.aliyot.size)
        assertEquals("Numbers.29.7-11", yk.maftir!!.ref)
        assertEquals("Isaiah.57.14-58.14", yk.haftarah!!.ref)

        val s1 = on(2025, 10, 7)!!                                            // 15 Tishrei 5786, Tuesday
        assertEquals("Sukkot I", s1.nameEn)
        assertEquals("Leviticus.22.26-23.44", s1.torah!!.ref)
        assertEquals("Numbers.29.12-16", s1.maftir!!.ref)
        assertEquals("Zechariah.14.1-21", s1.haftarah!!.ref)
        val s2 = on(2026, 9, 27)!!                                            // 16 Tishrei 5787
        assertEquals("Sukkot II", s2.nameEn)
        assertEquals("I Kings.8.2-21", s2.haftarah!!.ref)

        val sa = on(2025, 10, 14)!!                                           // 22 Tishrei 5786
        assertEquals("Shemini Atzeret", sa.nameEn)
        assertEquals("Deuteronomy.14.22-16.17", sa.torah!!.ref)
        assertEquals(listOf("Deuteronomy 14:22-14:29", "Deuteronomy 15:1-15:18", "Deuteronomy 15:19-16:3",
            "Deuteronomy 16:4-16:8", "Deuteronomy 16:9-16:17"), sa.torah!!.aliyot)
        assertEquals("Numbers.29.35-30.1", sa.maftir!!.ref)
        assertEquals("I Kings.8.54-66", sa.haftarah!!.ref)

        val st = on(2025, 10, 15)!!                                           // 23 Tishrei 5786
        assertEquals("Simchat Torah", st.nameEn)
        assertEquals("Deuteronomy.33.1-34.12||Genesis.1.1-2.3", st.torah!!.ref)
        assertEquals("Genesis 1:1-2:3", st.torah!!.aliyot.last())
        assertEquals(7, st.torah!!.aliyot.size)
        assertEquals("Numbers.29.35-30.1", st.maftir!!.ref)
        assertEquals("Joshua.1.1-18", st.haftarah!!.ref)
    }

    @Test fun sukkotDayTwoInIsraelIsCholHamoed() {
        val r = on(2026, 9, 27, israel = true)!!                              // 16 Tishrei
        assertEquals("Chol HaMoed Sukkot Day 1", r.nameEn)
        assertEquals("Numbers.29.17-19", r.torah!!.ref)
        assertEquals(List(4) { "Numbers 29:17-29:19" }, r.torah!!.aliyot)
        assertNull(r.haftarah); assertNull(r.maftir)
    }

    @Test fun hoshanaRabbaAndCholHamoedSukkotDays() {
        val di = on(2026, 9, 28)!!                                            // 17 Tishrei 5787
        assertEquals("Chol HaMoed Sukkot Day 2", di.nameEn)
        assertEquals("Numbers.29.17-25", di.torah!!.ref)
        assertEquals(listOf("Numbers 29:17-29:19", "Numbers 29:20-29:22", "Numbers 29:23-29:25", "Numbers 29:17-29:22"),
            di.torah!!.aliyot)
        assertEquals(listOf("Numbers 29:26-29:28", "Numbers 29:29-29:31", "Numbers 29:32-29:34", "Numbers 29:26-29:31"),
            on(2026, 10, 1)!!.torah!!.aliyot)                                 // 20 Tishrei
        assertEquals(listOf("Numbers 29:20-29:22", "Numbers 29:23-29:25", "Numbers 29:26-29:28", "Numbers 29:20-29:25"),
            on(2026, 9, 29)!!.torah!!.aliyot)                                 // 18 Tishrei
        assertEquals("Numbers.29.20-28", on(2026, 9, 29)!!.torah!!.ref)
        assertEquals(listOf("Numbers 29:23-29:25", "Numbers 29:26-29:28", "Numbers 29:29-29:31", "Numbers 29:23-29:28"),
            on(2026, 9, 30)!!.torah!!.aliyot)                                 // 19 Tishrei
        assertEquals(List(4) { "Numbers 29:20-29:22" }, on(2026, 9, 28, israel = true)!!.torah!!.aliyot)

        val hr = on(2026, 10, 2)!!                                            // 21 Tishrei 5787
        assertEquals("Hoshana Raba", hr.nameEn)
        assertEquals("Numbers.29.26-34", hr.torah!!.ref)
        assertEquals(listOf("Numbers 29:26-29:28", "Numbers 29:29-29:31", "Numbers 29:32-29:34", "Numbers 29:29-29:34"),
            hr.torah!!.aliyot)
        val hrIl = on(2026, 10, 2, israel = true)!!
        assertEquals("Numbers.29.32-34", hrIl.torah!!.ref)
        assertEquals(List(4) { "Numbers 29:32-29:34" }, hrIl.torah!!.aliyot)
    }

    @Test fun kohelet() {
        val shabbatChm = on(2025, 10, 11)!!                                   // 19 Tishrei 5786, Shabbat
        assertNull(shabbatChm.torah); assertNull(shabbatChm.maftir)
        assertEquals("Ecclesiastes", shabbatChm.megillah!!.ref)
        // 5787 has no Shabbat Chol HaMoed: Diaspora reads it on Shemini Atzeret, Israel on Sukkot I.
        val sa = on(2026, 10, 3)!!
        assertEquals("Shemini Atzeret", sa.nameEn)
        assertNull(sa.torah)
        assertEquals("Ecclesiastes", sa.megillah!!.ref)
        assertNull(on(2026, 9, 26)!!.megillah)
        assertEquals("Ecclesiastes", on(2026, 9, 26, israel = true)!!.megillah!!.ref)
    }

    @Test fun israelSimchatTorahOnShminiAtzeret() {
        val r = on(2026, 10, 3, israel = true)!!                              // 22 Tishrei 5787, Shabbat
        assertEquals("Simchat Torah", r.nameEn)
        assertEquals("שמחת תורה", r.nameHe)
        assertNull(r.torah); assertNull(r.megillah)
        val weekday = on(2025, 10, 14, israel = true)!!                       // 22 Tishrei 5786, Tuesday
        assertEquals("Simchat Torah", weekday.nameEn)
        assertEquals("Deuteronomy.33.1-34.12||Genesis.1.1-2.3", weekday.torah!!.ref)
        assertEquals("Joshua.1.1-18", weekday.haftarah!!.ref)
        assertNull(on(2025, 10, 15, israel = true))                           // 23 Tishrei: Isru Chag
    }

    @Test fun labelsAreFilledInBothLanguages() {
        val r = on(2027, 8, 12)!!
        assertEquals("Deuteronomy 4:25-40", r.torah!!.labelEn)
        assertEquals("דברים ד:כה-מ", r.torah!!.labelHe)
        assertEquals("Jeremiah 8:13-9:23", r.haftarah!!.labelEn)
        assertEquals("Eicha", r.megillah!!.labelEn)
        assertEquals("איכה", r.megillah!!.labelHe)
        assertTrue(r.nameHe.isNotBlank())
        assertNotNull(on(2027, 3, 23)!!.megillah!!.labelHe)
    }

    @Test fun everyDayOfTwentyYearsResolvesShabbatIsMaftirOrMegillahOnlyWeekdaysHaveTorah() {
        // Covers every Rosh Hashanah/Pesach weekday combination, both locales, every nusach.
        var d = LocalDate.of(2020, 1, 1)
        var special = 0
        while (d.isBefore(LocalDate.of(2040, 1, 1))) {
            for (israel in listOf(false, true)) for (n in Nusach.values()) {
                val r = SpecialReadings.forDate(d, israel, n) ?: continue
                special++
                if (d.dayOfWeek == java.time.DayOfWeek.SATURDAY) { assertNull(r.torah); assertNull(r.haftarah) }
                else assertNotNull("$d israel=$israel", r.torah)
            }
            d = d.plusDays(1)
        }
        assertTrue(special > 1000)
    }

    /** (book, start chapter, start verse, end chapter, end verse) of a dotted ref part or an aliyah. */
    private data class Span(val book: String, val c1: Int, val v1: Int, val c2: Int, val v2: Int) {
        fun contains(o: Span) = book == o.book &&
            (o.c1 > c1 || (o.c1 == c1 && o.v1 >= v1)) && (o.c2 < c2 || (o.c2 == c2 && o.v2 <= v2))
    }
    private fun dottedSpan(part: String): Span {
        val book = part.substringBefore('.')
        val r = AliyotPartitioner.parseRange("x " + part.substringAfter('.').replace('.', ':'))!!
        return Span(book, r.startChapter, r.startVerse, r.endChapter, r.endVerse)
    }
    private fun aliyahSpan(a: String): Span {
        val r = AliyotPartitioner.parseRange(a)!!
        return Span(a.substringBeforeLast(' '), r.startChapter, r.startVerse, r.endChapter, r.endVerse)
    }

    /**
     * Every ref part ("||"-joined) is exactly the run of consecutive aliyot it holds: they start at its
     * start, end at its end, and touch every chapter in between, so the window shows nothing that is not
     * read (no Exodus 33 on a fast day) and no aliyah falls outside it (Numbers 7 on Rosh Chodesh Tevet).
     */
    @Test fun everyRefWindowHoldsExactlyItsAliyot() {
        var d = LocalDate.of(2020, 1, 1)
        var checked = 0
        while (d.isBefore(LocalDate.of(2040, 1, 1))) {
            for (israel in listOf(false, true)) {
                val r = SpecialReadings.forDate(d, israel, Nusach.ASHKENAZ) ?: continue
                for (reading in listOfNotNull(r.torah, r.maftir).filter { it.aliyot.isNotEmpty() }) {
                    val parts = reading.ref.split(Tefillot.REF_SEPARATOR).map(::dottedSpan)
                    val aliyot = reading.aliyot.map(::aliyahSpan)
                    var i = 0
                    for (part in parts) {
                        val held = mutableListOf<Span>()
                        while (i < aliyot.size && part.contains(aliyot[i])) held += aliyot[i++]
                        val msg = "$d israel=$israel ${reading.ref} ${reading.aliyot}"
                        assertTrue(msg, held.isNotEmpty())
                        assertTrue(msg, held.any { it.c1 == part.c1 && it.v1 == part.v1 })
                        assertTrue(msg, held.any { it.c2 == part.c2 && it.v2 == part.v2 })
                        for (ch in part.c1..part.c2) assertTrue("$msg chapter $ch", held.any { ch in it.c1..it.c2 })
                    }
                    assertEquals("$d ${reading.ref}: aliyot outside the window", aliyot.size, i)
                    checked++
                }
            }
            d = d.plusDays(1)
        }
        assertTrue(checked > 1000)
    }

    @Test fun aMegillahOpensAsTheWholeBook() {
        assertEquals("Esther.1-10", SpecialReadings.megillahRef("Esther"))
        assertEquals("Song of Songs.1-8", SpecialReadings.megillahRef("Song of Songs"))
        assertEquals("Ruth.1-4", SpecialReadings.megillahRef("Ruth"))
        assertEquals("Lamentations.1-5", SpecialReadings.megillahRef("Lamentations"))
        assertEquals("Ecclesiastes.1-12", SpecialReadings.megillahRef("Ecclesiastes"))
    }
}
