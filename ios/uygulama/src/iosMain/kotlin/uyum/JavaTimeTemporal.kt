@file:Suppress("unused", "PackageDirectoryMismatch")
package java.time.temporal

import kotlinx.datetime.daysUntil

enum class ChronoUnit {
    DAYS;
    fun between(a: java.time.LocalDate, b: java.time.LocalDate): Long = a.d.daysUntil(b.d).toLong()
}
