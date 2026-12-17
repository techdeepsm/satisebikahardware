package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.CreateLoginResult
import com.satisebika.hardware.core.model.LOGIN_EMAIL_DOMAIN
import com.satisebika.hardware.core.model.SignInResult
import com.satisebika.hardware.core.model.displayLogin
import kotlinx.coroutines.flow.StateFlow

/**
 * Admin sign-in. The server decides who is an admin and what they may do; this only keeps
 * the phone's copy of that answer and the tokens that prove it.
 */
interface AdminAuthRepository {
    val session: StateFlow<AdminSession>

    /** [login] is an email, mobile number or username. */
    suspend fun signIn(login: String, password: String): SignInResult

    /**
     * Makes the login of a staff member the owner already added by mobile number or username,
     * using the join code the owner sees under Staff. Access starts at once.
     */
    suspend fun createLogin(login: String, code: String, password: String): CreateLoginResult

    /** Forgets the sign-in on this phone and tells the server, when it can be reached. */
    suspend fun signOut()

    /** Asks the server again who this admin is, so a role change or removal shows up. */
    suspend fun refreshAccount()

    /** A valid access token for admin requests, renewed when close to expiry; null when signed out. */
    suspend fun accessToken(): String?
}

/**
 * Checks the login form before anything is sent.
 *
 * Staff sign in with a mobile number or a username. Supabase Auth needs an email for a password
 * login, so each one is stored as a made-up address on a domain that can never receive mail
 * ([LOGIN_DOMAIN]). The database (private.login_email) and the staff-signup function use the
 * same mapping. A real email still works, so earlier logins keep working.
 */
object AdminSignInRules {
    const val LOGIN_DOMAIN = LOGIN_EMAIL_DOMAIN

    private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    private val SEPARATORS = Regex("[\\s().-]")
    private val DIGITS = Regex("^\\+?[0-9]+$")
    private val MOBILE = Regex("^[6-9][0-9]{9}$")
    private val USERNAME = Regex("^[a-z][a-z0-9._]{2,19}$")
    private val CODE = Regex("^[0-9]{6}$")

    /** The stored email for what someone typed, or null when it isn't an email, mobile number or username. */
    fun loginEmail(input: String): String? {
        val s = input.trim().lowercase()
        if ('@' in s) return s.takeIf { EMAIL.matches(it) }
        var d = s.replace(SEPARATORS, "")
        if (DIGITS.matches(d)) {
            d = d.removePrefix("+")
            if (d.length == 12 && d.startsWith("91")) d = d.substring(2)
            else if (d.length == 11 && d.startsWith("0")) d = d.substring(1)
            return if (MOBILE.matches(d)) "m$d@$LOGIN_DOMAIN" else null
        }
        return if (USERNAME.matches(s)) "u.$s@$LOGIN_DOMAIN" else null
    }

    /** True for a mobile number or username, which join with a code rather than by email. */
    fun isMobileOrUsername(input: String): Boolean = loginEmail(input)?.endsWith("@$LOGIN_DOMAIN") == true

    /** How a stored login reads to people: the mobile number, the username, or the email. */
    fun display(email: String): String = displayLogin(email)

    /** What is sent to the server: the stored email, or the cleaned text when it isn't valid. */
    fun cleanEmail(input: String): String = loginEmail(input) ?: input.trim().lowercase()

    fun isEmailValid(input: String): Boolean = loginEmail(input) != null

    fun canSubmit(login: String, password: String): Boolean = isEmailValid(login) && password.isNotEmpty()

    /** New logins need at least this many characters. */
    const val NEW_PASSWORD_MIN = 8

    fun cleanCode(code: String): String = code.filter { !it.isWhitespace() }

    fun isCodeValid(code: String): Boolean = CODE.matches(cleanCode(code))

    fun canCreate(login: String, code: String, password: String, repeat: String): Boolean =
        isMobileOrUsername(login) && isCodeValid(code) && password.length >= NEW_PASSWORD_MIN && password == repeat
}
