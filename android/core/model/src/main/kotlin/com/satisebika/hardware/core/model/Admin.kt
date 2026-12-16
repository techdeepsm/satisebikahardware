package com.satisebika.hardware.core.model

/** A signed-in admin as the server describes them. The app only ever checks [permissions]. */
data class AdminAccount(
    val userId: String,
    val email: String,
    val displayName: String,
    val roleName: LocalizedText,
    val permissions: Set<String>,
) {
    fun can(permission: String): Boolean = permission in permissions

    /** What to call the admin on screen: their name, or their email when no name is set. */
    val label: String get() = displayName.ifBlank { email }
}

/** Where admin sign-in stands on this phone. */
sealed interface AdminSession {
    /** Still reading the saved sign-in from the phone. */
    data object Restoring : AdminSession

    data object SignedOut : AdminSession

    data class SignedIn(val account: AdminAccount) : AdminSession
}

/** Why a sign-in didn't work, in terms the login screen can explain. */
enum class SignInError {
    /** The email or password is wrong (the server never says which). */
    WRONG_DETAILS,

    /** The account exists but its email hasn't been confirmed yet. */
    EMAIL_NOT_CONFIRMED,

    /** The password was right, but this account isn't an active admin. */
    NOT_ADMIN,

    TOO_MANY_TRIES,
    OFFLINE,
    SERVER,

    /** The app was built without the shop's server details. */
    NOT_CONFIGURED,
}

sealed interface SignInResult {
    data class Success(val account: AdminAccount) : SignInResult
    data class Failure(val error: SignInError) : SignInResult
}
