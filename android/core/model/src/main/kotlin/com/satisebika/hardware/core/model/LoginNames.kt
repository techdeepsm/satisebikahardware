package com.satisebika.hardware.core.model

/** Mobile and username logins are stored as a made-up email on this domain, never a real inbox. */
const val LOGIN_EMAIL_DOMAIN = "login.satisebika.invalid"

/** How a stored login reads to people: the mobile number, the username, or the real email. */
fun displayLogin(email: String): String {
    val lower = email.lowercase()
    if (!lower.endsWith("@$LOGIN_EMAIL_DOMAIN")) return email
    val local = lower.substringBefore('@')
    return when {
        local.startsWith("u.") -> local.removePrefix("u.")
        local.startsWith("m") -> local.removePrefix("m")
        else -> local
    }
}
