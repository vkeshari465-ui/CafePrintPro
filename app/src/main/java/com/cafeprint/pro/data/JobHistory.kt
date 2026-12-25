package com.cafeprint.pro.data

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Local receipt list: time, job type, copies, amount. Never names, numbers or images. */
class JobHistory(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("jobs", Context.MODE_PRIVATE)

    fun all(): List<String> = prefs.getString("list", "")!!.lines().filter { it.isNotBlank() }

    fun add(job: String, copies: Int, amount: Int) {
        val time = SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH).format(Date())
        val line = "$time | $job | x$copies | ₹$amount"
        prefs.edit().putString("list", (listOf(line) + all()).take(200).joinToString("\n")).apply()
    }

    fun clear() = prefs.edit().clear().apply()
}
