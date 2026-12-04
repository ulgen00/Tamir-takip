// java.time, java.util.Locale/Date, java.text karşılıkları (iPhone): kotlinx-datetime üzerine, uygulamanın kullandığı kadarı.
@file:Suppress("unused", "PackageDirectoryMismatch", "UNUSED_PARAMETER")
package java.time

import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.minus
import kotlinx.datetime.daysUntil
import kotlinx.datetime.todayIn
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import java.time.format.TextStyle
import java.util.Locale

class LocalDate private constructor(internal val d: kotlinx.datetime.LocalDate) : Comparable<LocalDate> {
    companion object {
        fun now(): LocalDate = LocalDate(Clock.System.todayIn(TimeZone.currentSystemDefault()))
        fun parse(s: CharSequence): LocalDate = LocalDate(kotlinx.datetime.LocalDate.parse(s.toString()))
        fun of(y: Int, m: Int, d: Int) = LocalDate(kotlinx.datetime.LocalDate(y, m, d))
        internal fun of(d: kotlinx.datetime.LocalDate) = LocalDate(d)
    }
    val year get() = d.year
    val monthValue get() = d.monthNumber
    val dayOfMonth get() = d.dayOfMonth
    fun plusDays(n: Long) = LocalDate(d.plus(DatePeriod(days = n.toInt())))
    fun minusDays(n: Long) = LocalDate(d.minus(DatePeriod(days = n.toInt())))
    fun plusMonths(n: Long) = LocalDate(d.plus(DatePeriod(months = n.toInt())))
    fun minusMonths(n: Long) = LocalDate(d.minus(DatePeriod(months = n.toInt())))
    fun isBefore(o: LocalDate) = d < o.d
    fun isAfter(o: LocalDate) = d > o.d
    fun atStartOfDay() = LocalDateTime(this)
    override fun compareTo(other: LocalDate) = d.compareTo(other.d)
    override fun toString() = d.toString()
    override fun equals(other: Any?) = other is LocalDate && other.d == d
    override fun hashCode() = d.hashCode()
}

class LocalDateTime internal constructor(private val date: LocalDate) {
    fun toInstant(z: ZoneOffset): Instant = Instant(date.d.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds())
}

class ZoneOffset private constructor() { companion object { val UTC = ZoneOffset() } }

class Instant internal constructor(private val ms: Long) {
    companion object { fun ofEpochMilli(ms: Long) = Instant(ms) }
    fun toEpochMilli() = ms
    fun atZone(z: ZoneOffset) = ZonedDateTime(ms)
}
class ZonedDateTime internal constructor(private val ms: Long) {
    fun toLocalDate(): LocalDate = LocalDate.of(kotlinx.datetime.Instant.fromEpochMilliseconds(ms).toLocalDateTime(TimeZone.UTC).date)
}

enum class Month {
    JANUARY, FEBRUARY, MARCH, APRIL, MAY, JUNE, JULY, AUGUST, SEPTEMBER, OCTOBER, NOVEMBER, DECEMBER;
    val value get() = ordinal + 1
    /** Türkçe ay adları (uygulama yalnızca Türkçe) */
    fun getDisplayName(style: TextStyle, locale: Locale): String {
        val full = FULL_TR[ordinal]
        return if (style == TextStyle.SHORT || style == TextStyle.SHORT_STANDALONE) SHORT_TR[ordinal] else full
    }
    private companion object {
        val FULL_TR = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")
        val SHORT_TR = listOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")
    }
}

class YearMonth private constructor(val year: Int, val monthValue: Int) : Comparable<YearMonth> {
    companion object {
        fun now(): YearMonth = LocalDate.now().let { YearMonth(it.year, it.monthValue) }
        fun of(y: Int, m: Int) = YearMonth(y, m)
        fun parse(s: CharSequence): YearMonth {
            val p = s.toString().split("-")
            require(p.size == 2 && p[1].length == 2) { "Geçersiz ay: $s" }
            return YearMonth(p[0].toInt(), p[1].toInt().also { require(it in 1..12) })
        }
    }
    val month: Month get() = Month.entries[monthValue - 1]
    fun plusMonths(n: Long): YearMonth { val t = year * 12 + (monthValue - 1) + n.toInt(); return YearMonth(t.floorDiv(12), t.mod(12) + 1) }
    fun minusMonths(n: Long) = plusMonths(-n)
    fun atDay(d: Int) = LocalDate.of(year, monthValue, d)
    fun lengthOfMonth(): Int = atDay(1).plusMonths(1).minusDays(1).dayOfMonth
    override fun compareTo(other: YearMonth) = compareValuesBy(this, other, { it.year }, { it.monthValue })
    override fun toString() = year.toString().padStart(4, '0') + "-" + monthValue.toString().padStart(2, '0')
    override fun equals(other: Any?) = other is YearMonth && other.year == year && other.monthValue == monthValue
    override fun hashCode() = year * 31 + monthValue
}
