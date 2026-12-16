package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.AdminSession
import com.satisebika.hardware.core.model.CreateLoginResult
import com.satisebika.hardware.core.model.SignInResult
import kotlinx.coroutines.flow.StateFlow

/**
 * Admin sign-in. The server decides who is an admin and what they may do; this only keeps
 * the phone's copy of that answer and the tokens that prove it.
 */
interface AdminAuthRepository {
    val session: StateFlow<AdminSession>

    suspend fun signIn(email: String, password: String): SignInResult

    /**
     * Makes a new login for a staff member. It gives no admin access by itself: the owner adds
     * the email under Staff, and access starts once the email is confirmed.
     */
    suspend fun createLogin(email: String, password: String): CreateLoginResult

    /** Forgets the sign-in on this phone and tells the server, when it can be reached. */
    suspend fun signOut()

    /** Asks the server again who this admin is, so a role change or removal shows up. */
    suspend fun refreshAccount()

    /** A valid access token for admin requests, renewed when close to expiry; null when signed out. */
    suspend fun accessToken(): String?
}

/** Checks the login form before anything is sent. */
object AdminSignInRules {
    private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

    fun cleanEmail(email: String): String = email.trim().lowercase()

    fun isEmailValid(email: String): Boolean = EMAIL.matches(cleanEmail(email))

    fun canSubmit(email: String, password: String): Boolean = isEmailValid(email) && password.isNotEmpty()

    /** New logins need at least this many characters. */
    const val NEW_PASSWORD_MIN = 8

    fun canCreate(email: String, password: String, repeat: String): Boolean =
        isEmailValid(email) && password.length >= NEW_PASSWORD_MIN && password == repeat
}
