package com.simbiri.artnovax.account

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/**
 * The same rules as on the server, so that mistakes show before anything is
 * sent. The server has the last word.
 */
object AccountRules {
    const val MIN_PASSWORD_LENGTH = 15
    const val MAX_PASSWORD_LENGTH = 128
    const val CODE_LENGTH = 8

    /** When joining. Users who turn older keep their account, and staff may be older. */
    val AGE_TO_JOIN = 18..30

    val ACCOUNT_NAME_LENGTH = 3..50

    private val EMAIL = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun isEmailAddress(text: String): Boolean = EMAIL.matches(text.trim())

    fun isPassword(text: String): Boolean {
        // An emoji consists of two characters but counts as one.
        val length = text.count { !it.isLowSurrogate() }
        return length in MIN_PASSWORD_LENGTH..MAX_PASSWORD_LENGTH && text.isNotBlank()
    }

    fun isAccountName(text: String): Boolean = text.trim().length in ACCOUNT_NAME_LENGTH

    fun isCode(text: String): Boolean = text.length == CODE_LENGTH && text.all { it in '0'..'9' }

    /** Reads digits in the order day, month, year, or returns null. */
    fun birthDateOf(
        digits: String,
        today: LocalDate = today(),
    ): LocalDate? {
        if (digits.length != 8) return null
        val date = LocalDate.parseOrNull("${digits.substring(4)}-${digits.substring(2, 4)}-${digits.take(2)}")
        return date?.takeIf { it <= today && it.year >= 1900 }
    }

    fun hasAgeToJoin(
        birthDate: LocalDate,
        today: LocalDate = today(),
        isStaff: Boolean = false,
    ): Boolean = birthDate <= today.minus(AGE_TO_JOIN.first, DateTimeUnit.YEAR) && (isStaff ||
        birthDate > today.minus(AGE_TO_JOIN.last + 1, DateTimeUnit.YEAR))

    private fun today(): LocalDate = Clock.System.todayIn(TimeZoneContext.System.currentTimeZone())

    private fun LocalDate.Companion.parseOrNull(text: String): LocalDate? = try {
        parse(text)
    } catch (_: IllegalArgumentException) {
        null
    }
}
