package com.satisebika.hardware.core.domain

import com.satisebika.hardware.core.model.AddStaffOutcome
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AuditEntry
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.Permissions
import com.satisebika.hardware.core.model.RoleDraft
import com.satisebika.hardware.core.model.RoleProblem
import com.satisebika.hardware.core.model.StaffDirectory
import com.satisebika.hardware.core.model.StaffDraft
import com.satisebika.hardware.core.model.StaffEdit
import com.satisebika.hardware.core.model.StaffMember
import com.satisebika.hardware.core.model.StaffProblem
import com.satisebika.hardware.core.model.StaffRole

/** Staff, waiting invites and roles. The server's own rules decide what each admin may change. */
interface AdminStaffRepository {
    suspend fun directory(): AdminResult<StaffDirectory>
    suspend fun roles(): AdminResult<List<StaffRole>>
    suspend fun add(draft: StaffDraft): AdminResult<AddStaffOutcome>
    suspend fun update(edit: StaffEdit): AdminResult<StaffMember>
    suspend fun remove(userId: String): AdminResult<Unit>
    suspend fun cancelInvite(email: String): AdminResult<Unit>
    suspend fun saveRole(draft: RoleDraft): AdminResult<StaffRole>
    suspend fun deleteRole(id: String): AdminResult<Unit>
}

/** The activity log, newest first, a page at a time. */
interface AdminActivityRepository {
    /** Entries older than [beforeId] (or the newest when null), at most [limit]. */
    suspend fun page(beforeId: Long?, limit: Int): AdminResult<List<AuditEntry>>
}

/** A group of permissions, shown together in the role editor. */
data class PermissionGroup(val title: LocalizedText, val permissions: List<PermissionInfo>)

data class PermissionInfo(val key: String, val title: LocalizedText)

object StaffRules {
    const val NAME_MAX = 80
    const val ROLE_NAME_MAX = 60
    const val ACTIVITY_PAGE = 50

    fun staffProblems(draft: StaffDraft): Set<StaffProblem> = buildSet {
        if (!AdminSignInRules.isEmailValid(draft.email)) add(StaffProblem.EMAIL_INVALID)
        if (draft.roleId.isBlank()) add(StaffProblem.ROLE_MISSING)
    }

    fun roleProblems(draft: RoleDraft): Set<RoleProblem> = buildSet {
        if (draft.nameBn.isBlank() && draft.nameEn.isBlank()) add(RoleProblem.NAME_MISSING)
        if (draft.permissions.isEmpty()) add(RoleProblem.NO_PERMISSIONS)
    }

    fun draftOf(role: StaffRole) = RoleDraft(
        id = role.id,
        nameBn = role.name.bn,
        nameEn = role.name.en,
        permissions = role.permissions,
        isSystem = role.isSystem,
    )

    /** How many active people hold [roleId]. */
    fun peopleIn(roleId: String, members: List<StaffMember>): Int = members.count { it.roleId == roleId && it.active }

    /**
     * Whether this change would leave nobody active who can manage staff. The server refuses
     * such a change too; checking here lets the screen explain it before anything is sent.
     */
    fun leavesNoManager(
        members: List<StaffMember>,
        roles: List<StaffRole>,
        changedUserId: String,
        newRoleId: String?,
        newActive: Boolean,
    ): Boolean {
        val managerRoles = roles.filter { Permissions.STAFF_MANAGE in it.permissions }.mapTo(HashSet()) { it.id }
        return members.none { member ->
            if (member.userId == changedUserId) {
                newActive && newRoleId != null && newRoleId in managerRoles
            } else {
                member.active && member.roleId in managerRoles
            }
        }
    }

    /** Permissions a role may be given, in groups. Push is listed once push messages are built. */
    val GROUPS: List<PermissionGroup> = listOf(
        PermissionGroup(
            tr("সাধারণ", "General"),
            listOf(PermissionInfo(Permissions.DASHBOARD_VIEW, tr("আজকের হিসাব দেখা", "See the dashboard"))),
        ),
        PermissionGroup(
            tr("পণ্য", "Products"),
            listOf(
                PermissionInfo(Permissions.PRODUCTS_EDIT, tr("পণ্য যোগ ও বদল", "Add and edit products")),
                PermissionInfo(Permissions.PRODUCTS_ARCHIVE, tr("পণ্য সরানো", "Archive products")),
                PermissionInfo(Permissions.STOCK_EDIT, tr("স্টক বদল", "Change stock")),
                PermissionInfo(Permissions.CATEGORIES_EDIT, tr("বিভাগ সাজানো", "Edit categories")),
            ),
        ),
        PermissionGroup(
            tr("বিক্রি ও হিসাব", "Sales and money"),
            listOf(
                PermissionInfo(Permissions.SALES_CREATE, tr("বিল কাটা", "Make sales bills")),
                PermissionInfo(Permissions.PURCHASES_CREATE, tr("মাল আসা লেখা", "Record stock in")),
                PermissionInfo(Permissions.REPORTS_VIEW, tr("লাভ, কেনা দাম ও রিপোর্ট", "See profit, cost and reports")),
                PermissionInfo(Permissions.CASH_MANAGE, tr("দিনের ক্যাশ ও খরচ", "Daily cash and expenses")),
            ),
        ),
        PermissionGroup(
            tr("হোম পাতা", "Home page"),
            listOf(
                PermissionInfo(Permissions.BANNERS_EDIT, tr("ব্যানার", "Banners")),
                PermissionInfo(Permissions.NOTICES_EDIT, tr("নোটিস", "Notices")),
            ),
        ),
        PermissionGroup(
            tr("জিজ্ঞাসা", "Enquiries"),
            listOf(
                PermissionInfo(Permissions.ENQUIRIES_VIEW, tr("জিজ্ঞাসা দেখা", "See enquiries")),
                PermissionInfo(Permissions.ENQUIRIES_MANAGE, tr("জিজ্ঞাসার উত্তর ও নোট", "Handle enquiries")),
                PermissionInfo(Permissions.ENQUIRIES_EXPORT, tr("জিজ্ঞাসা ডাউনলোড", "Download enquiries")),
            ),
        ),
        PermissionGroup(
            tr("দোকান চালানো", "Running the shop"),
            listOf(
                PermissionInfo(Permissions.SETTINGS_EDIT, tr("দোকানের তথ্য ও সময়", "Shop details and hours")),
                PermissionInfo(Permissions.FEATURES_MANAGE, tr("ফিচার চালু/বন্ধ", "Switch features")),
                PermissionInfo(Permissions.STAFF_MANAGE, tr("কর্মী যোগ ও বদল", "Manage staff")),
                PermissionInfo(Permissions.ROLES_MANAGE, tr("ভূমিকা বদল", "Manage roles")),
                PermissionInfo(Permissions.AUDIT_VIEW, tr("কাজের খাতা দেখা", "See the activity log")),
            ),
        ),
    )

    private fun tr(bn: String, en: String) = LocalizedText(bn, en)
}
