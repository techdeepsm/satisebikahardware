package com.satisebika.hardware.core.model

import java.time.Instant

/** A person who can open admin, as the Staff screen lists them. */
data class StaffMember(
    val userId: String,
    val email: String,
    val displayName: String,
    val roleId: String,
    val active: Boolean,
) {
    val label: String get() = displayName.ifBlank { email }
}

/** An email the owner added before that person had a confirmed login. */
data class StaffInvite(
    val email: String,
    val displayName: String,
    val roleId: String,
    val createdAt: Instant,
)

/** Staff and waiting invites, read together for the Staff screen. */
data class StaffDirectory(
    val members: List<StaffMember>,
    val invites: List<StaffInvite>,
)

/** A role and what it may do. The app checks [permissions], never the name. */
data class StaffRole(
    val id: String,
    val name: LocalizedText,
    val permissions: Set<String>,
    val isSystem: Boolean,
)

/** What adding a staff email did. */
enum class AddStaffOutcome {
    /** A confirmed login with that email existed, so they can open admin now. */
    ADDED,

    /** No confirmed login yet; access starts once they make and confirm one. */
    INVITED,

    /** That email is already on the staff list. */
    ALREADY_STAFF,
}

/** The add-staff form. */
data class StaffDraft(
    val email: String = "",
    val displayName: String = "",
    val roleId: String = "",
)

/** A staff member's editable details. */
data class StaffEdit(
    val userId: String,
    val displayName: String,
    val roleId: String,
    val active: Boolean,
)

/** The role editor's form. [id] is null for a new role. */
data class RoleDraft(
    val id: String? = null,
    val nameBn: String = "",
    val nameEn: String = "",
    val permissions: Set<String> = emptySet(),
    val isSystem: Boolean = false,
)

enum class StaffProblem { EMAIL_INVALID, ROLE_MISSING }

enum class RoleProblem { NAME_MISSING, NO_PERMISSIONS }

enum class AuditAction { INSERT, UPDATE, DELETE }

/** One changed field in an activity-log entry; values are shown as the server stored them. */
data class AuditChange(val field: String, val old: String?, val new: String?)

/** One line of the activity log: who changed what, and when. */
data class AuditEntry(
    val id: Long,
    val at: Instant,
    val actorEmail: String?,
    val table: String,
    val label: String?,
    val action: AuditAction,
    val changes: List<AuditChange>,
)

/** What making a new staff login did. */
enum class CreateLoginResult {
    /** The login exists; a confirmation email is on its way. */
    CHECK_EMAIL,

    /** The login exists and needs no email confirmation, so it can sign in now. */
    READY,

    /** That email already has a login. */
    ALREADY_EXISTS,

    /** The server wants a longer or stronger password. */
    WEAK_PASSWORD,

    TOO_MANY_TRIES,
    OFFLINE,
    SERVER,
    NOT_CONFIGURED,
}
