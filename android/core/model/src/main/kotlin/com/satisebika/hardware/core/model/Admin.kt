package com.satisebika.hardware.core.model

/** A signed-in admin as the server describes them. The app only ever checks [permissions]. */
data class AdminAccount(
    val userId: String,
    val email: String,
    val displayName: String,
    val roleName: LocalizedText,
    val permissions: Set<String>,
    /**
     * True for the demo login: it works in a separate demo copy of the shop's data, so what it
     * does never reaches the real shop or the customer app.
     */
    val isDemo: Boolean = false,
) {
    fun can(permission: String): Boolean = permission in permissions

    /** The login as people know it: the mobile number, the username, or the email. */
    val login: String get() = displayLogin(email)

    /** What to call the admin on screen: their name, or their login when no name is set. */
    val label: String get() = displayName.ifBlank { login }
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

/** Why an admin read or save didn't work. */
enum class AdminError {
    /** No connection. Nothing was changed; the admin can try again. */
    OFFLINE,

    /** The sign-in ended (expired, removed or deactivated). */
    SIGNED_OUT,

    /** The server refused: this role lacks the permission, or a rule was broken. */
    NOT_ALLOWED,

    /** Something on the server went wrong. */
    SERVER,

    /** A picked file (a photo) could not be read on the phone. Nothing was sent. */
    BAD_FILE,
}

/** The outcome of an admin read or save. */
sealed interface AdminResult<out T> {
    data class Ok<T>(val value: T) : AdminResult<T>
    data class Failed(val error: AdminError, val detail: String? = null) : AdminResult<Nothing>
}

inline fun <T, R> AdminResult<T>.map(transform: (T) -> R): AdminResult<R> = when (this) {
    is AdminResult.Ok -> AdminResult.Ok(transform(value))
    is AdminResult.Failed -> this
}
