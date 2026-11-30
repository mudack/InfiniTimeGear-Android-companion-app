package com.mandarinpirate.pinetimegear.ui.screens.device_control

import android.content.Context
import android.text.format.DateFormat
import java.text.NumberFormat
import java.util.Date
import java.util.Locale

private const val MASK = "••"
private const val MILLIS_IN_MINUTE = 60_000L
const val MINUTES_IN_HOUR = 60L

/** "A1:A2:A3:A4:A5:A6" -> "A1:A2:••:••:••:A6" (first two and the last octet stay visible) */
fun maskMacAddress(mac: String): String {
    val octets = mac.split(":")
    if (octets.size != 6) return mac
    return listOf(octets[0], octets[1], MASK, MASK, MASK, octets[5]).joinToString(":")
}

/** Short time in the user's 12/24 h format */
fun formatTime(context: Context, millis: Long): String =
    DateFormat.getTimeFormat(context).format(Date(millis))

fun minutesSince(millis: Long, now: Long = System.currentTimeMillis()): Long =
    ((now - millis) / MILLIS_IN_MINUTE).coerceAtLeast(0)

/** 2016 -> "2,016" / "2 016" depending on the locale */
fun formatSteps(steps: Int, locale: Locale): String =
    NumberFormat.getIntegerInstance(locale).format(steps)

/** 1500 m -> "1.5" / "1,5" depending on the locale */
fun formatKilometers(meters: Int, locale: Locale): String =
    NumberFormat.getNumberInstance(locale).apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 1
    }.format(meters / 1000.0)

/** Share of the goal for a progress ring; 0 when the value or the goal is unknown */
fun goalFraction(value: Int?, goal: Int?): Float =
    if (value == null || goal == null || goal <= 0) 0f
    else (value.toFloat() / goal).coerceIn(0f, 1f)
