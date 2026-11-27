package com.kucingkita.app.ui

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val dateFmt = SimpleDateFormat("d MMM yyyy", Locale.getDefault())
private val dateTimeFmt = SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault())
fun fmtDate(ms: Long): String = dateFmt.format(Date(ms))
fun fmtDateTime(ms: Long): String = dateTimeFmt.format(Date(ms))
