package com.satisebika.hardware.core.common

import java.net.URLEncoder

/** Indian mobile numbers as customers type them: with or without +91 or 0, spaces, dashes, Bengali digits. */
object IndianPhone {
    /** "+91" followed by 10 digits starting 6-9, or null when [input] isn't such a number. */
    fun normalise(input: String): String? {
        // A trunk 0 ("0 89675…", "091 89675…") goes first, then the country code.
        val digits = input.mapNotNull { asciiDigit(it) }.joinToString("").trimStart('0')
        val local = if (digits.length == 12 && digits.startsWith("91")) digits.substring(2) else digits
        return if (local.length == 10 && local.first() in '6'..'9') "+91$local" else null
    }

    /** Digits only, the way wa.me and tel: links want them ("918967547402"). */
    fun digitsOnly(phone: String): String = phone.mapNotNull { asciiDigit(it) }.joinToString("")

    private fun asciiDigit(c: Char): Char? = when (c) {
        in '0'..'9' -> c
        in '০'..'৯' -> '0' + (c - '০') // Bengali ০-৯
        else -> null
    }
}

/** Links that hand a contact action to another app (dialer, WhatsApp, maps). */
object ContactLinks {
    /** Opens the dialer with the number filled in; it never calls on its own. */
    fun dial(phone: String): String = "tel:+${IndianPhone.digitsOnly(phone)}"

    /** Opens a WhatsApp chat with [message] typed in, ready for the customer to send. */
    fun whatsapp(phone: String, message: String?): String {
        val base = "https://wa.me/${IndianPhone.digitsOnly(phone)}"
        return if (message.isNullOrBlank()) base else "$base?text=${encode(message)}"
    }

    /** A pin at the shop for any maps app, or a search for the address when there are no coordinates. */
    fun mapPin(latitude: Double?, longitude: Double?, label: String, address: String): String =
        if (latitude != null && longitude != null) {
            "geo:$latitude,$longitude?q=$latitude,$longitude(${encode(label)})"
        } else {
            "geo:0,0?q=${encode(address)}"
        }

    /** The same place in a browser, for phones with no maps app. */
    fun mapWeb(latitude: Double?, longitude: Double?, address: String): String {
        val query = if (latitude != null && longitude != null) "$latitude,$longitude" else address
        return "https://www.google.com/maps/search/?api=1&query=${encode(query)}"
    }

    private fun encode(text: String): String = URLEncoder.encode(text, "UTF-8").replace("+", "%20")
}
