package com.example.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {
    private val numberFormat: NumberFormat
        get() = NumberFormat.getNumberInstance(Locale.US).apply {
            maximumFractionDigits = 2
            minimumFractionDigits = 0
        }

    fun money(amount: Double, currencySymbol: String = "ر.س"): String {
        val formatted = numberFormat.format(if (kotlin.math.abs(amount) < 0.005) 0.0 else amount)
        return "$formatted $currencySymbol"
    }

    fun number(amount: Double): String {
        return numberFormat.format(if (kotlin.math.abs(amount) < 0.005) 0.0 else amount)
    }

    fun todayIso(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun dateShort(date: Date?): String {
        if (date == null) return "الآن"
        return SimpleDateFormat("yyyy/MM/dd", Locale.US).format(date)
    }

    fun dateTimeShort(date: Date?): String {
        if (date == null) return "الآن"
        return SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US).format(date)
    }

    fun monthKey(date: Date?): String {
        if (date == null) return SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
        return SimpleDateFormat("yyyy-MM", Locale.US).format(date)
    }

    fun yearKey(date: Date?): String {
        if (date == null) return SimpleDateFormat("yyyy", Locale.US).format(Date())
        return SimpleDateFormat("yyyy", Locale.US).format(date)
    }
}
