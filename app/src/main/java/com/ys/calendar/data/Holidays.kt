package com.ys.calendar.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.temporal.TemporalAdjusters

/**
 * Offline holiday engine.
 *
 * Etar gets holidays from a separate provider app. YS Calendar computes them
 * instead: a rule engine for everything that can be derived from the Gregorian
 * calendar (fixed dates, nth weekdays, Easter offsets, US/UK "observed" shifts)
 * plus a small table for the Islamic holidays, which cannot be derived and are
 * therefore listed for 2024-2031 (accurate to about a day, as they depend on
 * local moon sighting).
 */
data class Holiday(
    val date: LocalDate,
    val name: String,
    val countryCode: String,
)

enum class HolidayCountry(val code: String, val label: String) {
    NONE("", "No holidays"),
    US("US", "United States"),
    GB("GB", "United Kingdom"),
    CA("CA", "Canada"),
    DE("DE", "Germany"),
    FR("FR", "France"),
    IN("IN", "India"),
    BD("BD", "Bangladesh"),
    JP("JP", "Japan"),
    AU("AU", "Australia");

    companion object {
        fun from(code: String?): HolidayCountry =
            entries.firstOrNull { it.code == code } ?: NONE
    }
}

private sealed interface Rule {
    data class Fixed(val month: Month, val day: Int, val name: String, val observed: Boolean = false) : Rule
    data class Nth(val month: Month, val dow: DayOfWeek, val n: Int, val name: String) : Rule
    data class Easter(val offsetDays: Long, val name: String) : Rule
    data class Islamic(val key: String, val name: String) : Rule
    data class After(val month: Month, val day: Int, val name: String) : Rule
}

object Holidays {

    private val easterCache = HashMap<Int, LocalDate>()

    fun easter(year: Int): LocalDate = easterCache.getOrPut(year) {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = ((h + l - 7 * m + 114) % 31) + 1
        LocalDate.of(year, month, day)
    }

    /** Islamic holidays by Gregorian year — approximate, moon-sighting dependent. */
    private val islamic: Map<String, Map<Int, String>> = mapOf(
        "eid_fitr" to mapOf(
            2024 to "04-10", 2025 to "03-31", 2026 to "03-20", 2027 to "03-10",
            2028 to "02-26", 2029 to "02-14", 2030 to "02-04", 2031 to "01-25",
        ),
        "eid_adha" to mapOf(
            2024 to "06-17", 2025 to "06-07", 2026 to "05-27", 2027 to "05-17",
            2028 to "05-05", 2029 to "04-24", 2030 to "04-13", 2031 to "04-02",
        ),
        "ashura" to mapOf(
            2024 to "07-17", 2025 to "07-06", 2026 to "06-26", 2027 to "06-16",
            2028 to "06-04", 2029 to "05-24", 2030 to "05-13", 2031 to "05-02",
        ),
        "milad" to mapOf(
            2024 to "09-16", 2025 to "09-05", 2026 to "08-26", 2027 to "08-15",
            2028 to "08-03", 2029 to "07-24", 2030 to "07-13", 2031 to "07-02",
        ),
        "diwali" to mapOf(
            2024 to "11-01", 2025 to "10-21", 2026 to "11-08", 2027 to "10-29",
            2028 to "10-17", 2029 to "11-05", 2030 to "10-26", 2031 to "10-15",
        ),
        "holi" to mapOf(
            2024 to "03-25", 2025 to "03-14", 2026 to "03-04", 2027 to "03-22",
            2028 to "03-11", 2029 to "03-01", 2030 to "03-20", 2031 to "03-09",
        ),
        "durga_puja" to mapOf(
            2024 to "10-12", 2025 to "10-02", 2026 to "10-20", 2027 to "10-09",
            2028 to "09-27", 2029 to "10-16", 2030 to "10-05", 2031 to "09-24",
        ),
        "buddha_purnima" to mapOf(
            2024 to "05-23", 2025 to "05-12", 2026 to "05-31", 2027 to "05-20",
            2028 to "05-09", 2029 to "05-27", 2030 to "05-17", 2031 to "05-06",
        ),
    )

    private val rules: Map<HolidayCountry, List<Rule>> = mapOf(
        HolidayCountry.US to listOf(
            Rule.Fixed(Month.JANUARY, 1, "New Year's Day", observed = true),
            Rule.Nth(Month.JANUARY, DayOfWeek.MONDAY, 3, "Martin Luther King Jr. Day"),
            Rule.Nth(Month.FEBRUARY, DayOfWeek.MONDAY, 3, "Presidents' Day"),
            Rule.Nth(Month.MAY, DayOfWeek.MONDAY, -1, "Memorial Day"),
            Rule.Fixed(Month.JUNE, 19, "Juneteenth", observed = true),
            Rule.Fixed(Month.JULY, 4, "Independence Day", observed = true),
            Rule.Nth(Month.SEPTEMBER, DayOfWeek.MONDAY, 1, "Labor Day"),
            Rule.Nth(Month.OCTOBER, DayOfWeek.MONDAY, 2, "Columbus Day"),
            Rule.Fixed(Month.NOVEMBER, 11, "Veterans Day", observed = true),
            Rule.Nth(Month.NOVEMBER, DayOfWeek.THURSDAY, 4, "Thanksgiving Day"),
            Rule.Fixed(Month.DECEMBER, 25, "Christmas Day", observed = true),
        ),
        HolidayCountry.GB to listOf(
            Rule.Fixed(Month.JANUARY, 1, "New Year's Day", observed = true),
            Rule.Easter(-2, "Good Friday"),
            Rule.Easter(1, "Easter Monday"),
            Rule.Nth(Month.MAY, DayOfWeek.MONDAY, 1, "Early May bank holiday"),
            Rule.Nth(Month.MAY, DayOfWeek.MONDAY, -1, "Spring bank holiday"),
            Rule.Nth(Month.AUGUST, DayOfWeek.MONDAY, -1, "Summer bank holiday"),
            Rule.Fixed(Month.DECEMBER, 25, "Christmas Day", observed = true),
            Rule.Fixed(Month.DECEMBER, 26, "Boxing Day", observed = true),
        ),
        HolidayCountry.CA to listOf(
            Rule.Fixed(Month.JANUARY, 1, "New Year's Day", observed = true),
            Rule.Easter(-2, "Good Friday"),
            Rule.After(Month.MAY, 24, "Victoria Day"),
            Rule.Fixed(Month.JULY, 1, "Canada Day", observed = true),
            Rule.Nth(Month.SEPTEMBER, DayOfWeek.MONDAY, 1, "Labour Day"),
            Rule.Nth(Month.OCTOBER, DayOfWeek.MONDAY, 2, "Thanksgiving"),
            Rule.Fixed(Month.NOVEMBER, 11, "Remembrance Day"),
            Rule.Fixed(Month.DECEMBER, 25, "Christmas Day", observed = true),
            Rule.Fixed(Month.DECEMBER, 26, "Boxing Day", observed = true),
        ),
        HolidayCountry.DE to listOf(
            Rule.Fixed(Month.JANUARY, 1, "Neujahr"),
            Rule.Easter(-2, "Karfreitag"),
            Rule.Easter(1, "Ostermontag"),
            Rule.Fixed(Month.MAY, 1, "Tag der Arbeit"),
            Rule.Easter(39, "Christi Himmelfahrt"),
            Rule.Easter(50, "Pfingstmontag"),
            Rule.Fixed(Month.OCTOBER, 3, "Tag der Deutschen Einheit"),
            Rule.Fixed(Month.DECEMBER, 25, "1. Weihnachtstag"),
            Rule.Fixed(Month.DECEMBER, 26, "2. Weihnachtstag"),
        ),
        HolidayCountry.FR to listOf(
            Rule.Fixed(Month.JANUARY, 1, "Jour de l'An"),
            Rule.Easter(1, "Lundi de Pâques"),
            Rule.Fixed(Month.MAY, 1, "Fête du Travail"),
            Rule.Fixed(Month.MAY, 8, "Victoire 1945"),
            Rule.Easter(39, "Ascension"),
            Rule.Easter(50, "Lundi de Pentecôte"),
            Rule.Fixed(Month.JULY, 14, "Fête nationale"),
            Rule.Fixed(Month.AUGUST, 15, "Assomption"),
            Rule.Fixed(Month.NOVEMBER, 1, "Toussaint"),
            Rule.Fixed(Month.NOVEMBER, 11, "Armistice"),
            Rule.Fixed(Month.DECEMBER, 25, "Noël"),
        ),
        HolidayCountry.IN to listOf(
            Rule.Fixed(Month.JANUARY, 26, "Republic Day"),
            Rule.Islamic("holi", "Holi"),
            Rule.Islamic("buddha_purnima", "Buddha Purnima"),
            Rule.Fixed(Month.AUGUST, 15, "Independence Day"),
            Rule.Islamic("eid_fitr", "Eid al-Fitr"),
            Rule.Islamic("eid_adha", "Eid al-Adha"),
            Rule.Islamic("ashura", "Muharram"),
            Rule.Fixed(Month.OCTOBER, 2, "Gandhi Jayanti"),
            Rule.Islamic("durga_puja", "Durga Puja"),
            Rule.Islamic("diwali", "Diwali"),
            Rule.Islamic("milad", "Milad-un-Nabi"),
            Rule.Fixed(Month.DECEMBER, 25, "Christmas Day"),
        ),
        HolidayCountry.BD to listOf(
            Rule.Fixed(Month.FEBRUARY, 21, "Shaheed Day"),
            Rule.Fixed(Month.MARCH, 26, "Independence Day"),
            Rule.Fixed(Month.APRIL, 14, "Pohela Boishakh"),
            Rule.Fixed(Month.MAY, 1, "May Day"),
            Rule.Fixed(Month.AUGUST, 15, "National Mourning Day"),
            Rule.Fixed(Month.DECEMBER, 16, "Victory Day"),
            Rule.Fixed(Month.DECEMBER, 25, "Christmas Day"),
            Rule.Islamic("eid_fitr", "Eid al-Fitr"),
            Rule.Islamic("eid_adha", "Eid al-Adha"),
            Rule.Islamic("ashura", "Ashura"),
            Rule.Islamic("milad", "Eid-e-Miladunnabi"),
            Rule.Islamic("buddha_purnima", "Buddha Purnima"),
            Rule.Islamic("durga_puja", "Durga Puja"),
        ),
        HolidayCountry.JP to listOf(
            Rule.Fixed(Month.JANUARY, 1, "元日"),
            Rule.Nth(Month.JANUARY, DayOfWeek.MONDAY, 2, "成人の日"),
            Rule.Fixed(Month.FEBRUARY, 11, "建国記念の日"),
            Rule.Fixed(Month.FEBRUARY, 23, "天皇誕生日"),
            Rule.Fixed(Month.APRIL, 29, "昭和の日"),
            Rule.Fixed(Month.MAY, 3, "憲法記念日"),
            Rule.Fixed(Month.MAY, 4, "みどりの日"),
            Rule.Fixed(Month.MAY, 5, "こどもの日"),
            Rule.Nth(Month.JULY, DayOfWeek.MONDAY, 3, "海の日"),
            Rule.Fixed(Month.AUGUST, 11, "山の日"),
            Rule.Nth(Month.SEPTEMBER, DayOfWeek.MONDAY, 3, "敬老の日"),
            Rule.Nth(Month.OCTOBER, DayOfWeek.MONDAY, 2, "スポーツの日"),
            Rule.Fixed(Month.NOVEMBER, 3, "文化の日"),
            Rule.Fixed(Month.NOVEMBER, 23, "勤労感謝の日"),
        ),
        HolidayCountry.AU to listOf(
            Rule.Fixed(Month.JANUARY, 1, "New Year's Day", observed = true),
            Rule.Fixed(Month.JANUARY, 26, "Australia Day", observed = true),
            Rule.Easter(-2, "Good Friday"),
            Rule.Easter(1, "Easter Monday"),
            Rule.Fixed(Month.APRIL, 25, "Anzac Day"),
            Rule.Nth(Month.JUNE, DayOfWeek.MONDAY, 2, "Queen's Birthday"),
            Rule.Fixed(Month.DECEMBER, 25, "Christmas Day", observed = true),
            Rule.Fixed(Month.DECEMBER, 26, "Boxing Day", observed = true),
        ),
    )

    /** All holidays of [country] inside the given year. */
    fun forYear(country: HolidayCountry, year: Int): List<Holiday> {
        if (country == HolidayCountry.NONE) return emptyList()
        val out = mutableListOf<Holiday>()
        rules[country].orEmpty().forEach { rule ->
            when (rule) {
                is Rule.Fixed -> {
                    val date = runCatching { LocalDate.of(year, rule.month, rule.day) }.getOrNull()
                        ?: return@forEach
                    out += Holiday(date, rule.name, country.code)
                    if (rule.observed) observedDay(date)?.let { out += Holiday(it, "${rule.name} (observed)", country.code) }
                }

                is Rule.Nth -> {
                    val date = nthWeekday(year, rule.month, rule.dow, rule.n)
                    out += Holiday(date, rule.name, country.code)
                }

                is Rule.Easter -> {
                    out += Holiday(easter(year).plusDays(rule.offsetDays), rule.name, country.code)
                }

                is Rule.After -> {
                    var d = LocalDate.of(year, rule.month, rule.day).plusDays(1)
                    while (d.dayOfWeek != DayOfWeek.MONDAY) d = d.plusDays(1)
                    out += Holiday(d, rule.name, country.code)
                }

                is Rule.Islamic -> {
                    val raw = islamic[rule.key]?.get(year) ?: return@forEach
                    val parts = raw.split("-")
                    out += Holiday(
                        LocalDate.of(year, parts[0].toInt(), parts[1].toInt()),
                        rule.name,
                        country.code,
                    )
                }
            }
        }
        return out.distinctBy { it.date to it.name }.sortedBy { it.date }
    }

    fun between(country: HolidayCountry, from: LocalDate, to: LocalDate): List<Holiday> {
        if (country == HolidayCountry.NONE) return emptyList()
        val out = mutableListOf<Holiday>()
        for (year in from.year..to.year) out += forYear(country, year)
        return out.filter { !it.date.isBefore(from) && !it.date.isAfter(to) }.sortedBy { it.date }
    }

    fun on(country: HolidayCountry, date: LocalDate): List<Holiday> =
        if (country == HolidayCountry.NONE) emptyList()
        else forYear(country, date.year).filter { it.date == date }

    /** US/UK convention: Saturday shifts back, Sunday shifts forward. */
    private fun observedDay(date: LocalDate): LocalDate? = when (date.dayOfWeek) {
        DayOfWeek.SATURDAY -> date.minusDays(1)
        DayOfWeek.SUNDAY -> date.plusDays(1)
        else -> null
    }

    private fun nthWeekday(year: Int, month: Month, dow: DayOfWeek, n: Int): LocalDate {
        val first = LocalDate.of(year, month, 1)
        return if (n > 0) {
            first.with(TemporalAdjusters.firstInMonth(dow)).plusWeeks((n - 1).toLong())
        } else {
            first.with(TemporalAdjusters.lastInMonth(dow))
        }
    }
}
