package com.satisebika.hardware.core.admindata

import com.satisebika.hardware.core.domain.AdminActivityRepository
import com.satisebika.hardware.core.domain.AdminSignInRules
import com.satisebika.hardware.core.domain.AdminStaffRepository
import com.satisebika.hardware.core.domain.StaffRules
import com.satisebika.hardware.core.model.AddStaffOutcome
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.AuditAction
import com.satisebika.hardware.core.model.AuditChange
import com.satisebika.hardware.core.model.AuditEntry
import com.satisebika.hardware.core.model.LocalizedText
import com.satisebika.hardware.core.model.RoleDraft
import com.satisebika.hardware.core.model.StaffDirectory
import com.satisebika.hardware.core.model.StaffDraft
import com.satisebika.hardware.core.model.StaffEdit
import com.satisebika.hardware.core.model.StaffInvite
import com.satisebika.hardware.core.model.StaffMember
import com.satisebika.hardware.core.model.StaffRole
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import java.net.URLEncoder
import javax.inject.Inject

@Serializable
internal data class StaffMemberDto(
    @SerialName("user_id") val userId: String,
    val email: String,
    @SerialName("display_name") val displayName: String = "",
    @SerialName("role_id") val roleId: String,
    val active: Boolean = true,
) {
    fun toModel() = StaffMember(userId, email, displayName, roleId, active)
}

@Serializable
internal data class StaffInviteDto(
    val email: String,
    @SerialName("display_name") val displayName: String = "",
    @SerialName("role_id") val roleId: String,
    @SerialName("created_at") val createdAt: String,
) {
    fun toModel() = StaffInvite(email, displayName, roleId, parseInstant(createdAt))
}

@Serializable
internal data class JoinCodeDto(
    val email: String,
    val code: String,
)

@Serializable
internal data class RoleDto(
    val id: String,
    @SerialName("name_bn") val nameBn: String = "",
    @SerialName("name_en") val nameEn: String = "",
    val permissions: List<String> = emptyList(),
    @SerialName("is_system") val isSystem: Boolean = false,
) {
    fun toModel() = StaffRole(id, LocalizedText(nameBn, nameEn), permissions.toSet(), isSystem)
}

/** Bookkeeping columns left out of the activity log's changed fields. */
private val HIDDEN_FIELDS = setOf("id", "user_id", "updated_at", "created_at", "created_by", "schema_version", "invited_by")

@Serializable
internal data class AuditDto(
    val id: Long,
    val at: String,
    @SerialName("actor_email") val actorEmail: String? = null,
    @SerialName("table_name") val tableName: String,
    val label: String? = null,
    val action: String,
    val changes: JsonObject = JsonObject(emptyMap()),
) {
    fun toModel(): AuditEntry {
        val kind = when (action) {
            "insert" -> AuditAction.INSERT
            "delete" -> AuditAction.DELETE
            else -> AuditAction.UPDATE
        }
        val lines = changes.entries
            .filterNot { it.key in HIDDEN_FIELDS }
            .map { (field, value) ->
                when (kind) {
                    AuditAction.UPDATE -> {
                        val pair = value as? JsonObject
                        AuditChange(field, pair?.get("old")?.display(), pair?.get("new")?.display())
                    }
                    AuditAction.INSERT -> AuditChange(field, null, value.display())
                    AuditAction.DELETE -> AuditChange(field, value.display(), null)
                }
            }
        return AuditEntry(id, parseInstant(at), actorEmail, tableName, label, kind, lines)
    }
}

/** A stored value as text: plain for text and numbers, compact JSON for lists and objects. */
internal fun JsonElement.display(): String? = when (this) {
    JsonNull -> null
    is JsonPrimitive -> contentOrNull
    is JsonArray -> joinToString(", ") { it.display().orEmpty() }
    is JsonObject -> toString()
}

/** Staff, invites and roles, read and changed with the admin's token. */
class SupabaseAdminStaffRepository @Inject constructor(
    private val rest: AdminRestClient,
) : AdminStaffRepository {

    override suspend fun directory(): AdminResult<StaffDirectory> {
        val members = rest.get("admins?select=user_id,email,display_name,role_id,active&order=created_at.asc")
            .decode(ListSerializer(StaffMemberDto.serializer())) { list -> list.map { it.toModel() } }
        if (members is AdminResult.Failed) return members
        val invites = rest.get("staff_invites?select=email,display_name,role_id,created_at&order=created_at.asc")
            .decode(ListSerializer(StaffInviteDto.serializer())) { list -> list.map { it.toModel() } }
        if (invites is AdminResult.Failed) return invites
        // Join codes are extra: if they can't be read, the invites still show without them.
        val codes = (
            rest.get("staff_join_codes?select=email,code")
                .decode(ListSerializer(JoinCodeDto.serializer())) { list -> list.associate { it.email to it.code } }
                as? AdminResult.Ok
            )?.value.orEmpty()
        return AdminResult.Ok(
            StaffDirectory(
                members = (members as AdminResult.Ok).value,
                invites = (invites as AdminResult.Ok).value.map { it.copy(joinCode = codes[it.email]) },
            ),
        )
    }

    override suspend fun roles(): AdminResult<List<StaffRole>> =
        rest.get("roles?select=id,name_bn,name_en,permissions,is_system&order=created_at.asc")
            .decode(ListSerializer(RoleDto.serializer())) { list -> list.map { it.toModel() } }

    override suspend fun add(draft: StaffDraft): AdminResult<AddStaffOutcome> {
        val body = buildJsonObject {
            put("p_email", JsonPrimitive(AdminSignInRules.cleanEmail(draft.email)))
            put("p_display_name", JsonPrimitive(draft.displayName.trim().take(StaffRules.NAME_MAX)))
            put("p_role_id", JsonPrimitive(draft.roleId))
        }
        return when (val result = rest.rpc("add_staff", body.toString())) {
            is AdminResult.Ok -> when (result.value.trim().trim('"')) {
                "added" -> AdminResult.Ok(AddStaffOutcome.ADDED)
                "invited" -> AdminResult.Ok(AddStaffOutcome.INVITED)
                "already" -> AdminResult.Ok(AddStaffOutcome.ALREADY_STAFF)
                else -> AdminResult.Failed(AdminError.SERVER)
            }
            is AdminResult.Failed -> result
        }
    }

    override suspend fun update(edit: StaffEdit): AdminResult<StaffMember> {
        val body = buildJsonObject {
            put("display_name", JsonPrimitive(edit.displayName.trim().take(StaffRules.NAME_MAX)))
            put("role_id", JsonPrimitive(edit.roleId))
            put("active", JsonPrimitive(edit.active))
        }
        return rest.update("admins", "user_id=eq.${encode(edit.userId)}", body.toString())
            .decode(ListSerializer(StaffMemberDto.serializer())) { it.first().toModel() }
    }

    override suspend fun remove(userId: String): AdminResult<Unit> =
        rest.delete("admins", "user_id=eq.${encode(userId)}").unit()

    override suspend fun cancelInvite(email: String): AdminResult<Unit> =
        rest.delete("staff_invites", "email=eq.${encode(email)}").unit()

    override suspend fun saveRole(draft: RoleDraft): AdminResult<StaffRole> {
        val body = buildJsonObject {
            put("name_bn", JsonPrimitive(draft.nameBn.trim().ifBlank { draft.nameEn.trim() }.take(StaffRules.ROLE_NAME_MAX)))
            put("name_en", JsonPrimitive(draft.nameEn.trim().take(StaffRules.ROLE_NAME_MAX)))
            put("permissions", JsonArray(draft.permissions.sorted().map(::JsonPrimitive)))
        }.toString()
        val id = draft.id
        val result = if (id == null) rest.insert("roles", body) else rest.update("roles", "id=eq.${encode(id)}", body)
        return result.decode(ListSerializer(RoleDto.serializer())) { it.first().toModel() }
    }

    override suspend fun deleteRole(id: String): AdminResult<Unit> =
        rest.delete("roles", "id=eq.${encode(id)}").unit()

    private fun <T, R> AdminResult<String>.decode(
        serializer: kotlinx.serialization.KSerializer<T>,
        transform: (T) -> R,
    ): AdminResult<R> = when (this) {
        is AdminResult.Ok -> try {
            AdminResult.Ok(transform(rest.json.decodeFromString(serializer, value)))
        } catch (e: kotlinx.serialization.SerializationException) {
            AdminResult.Failed(AdminError.SERVER)
        } catch (e: IllegalArgumentException) {
            AdminResult.Failed(AdminError.SERVER)
        } catch (e: NoSuchElementException) {
            AdminResult.Failed(AdminError.NOT_ALLOWED)
        }
        is AdminResult.Failed -> this
    }

    private fun AdminResult<String>.unit(): AdminResult<Unit> = when (this) {
        is AdminResult.Ok -> AdminResult.Ok(Unit)
        is AdminResult.Failed -> this
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}

/** The activity log, read with the admin's token (only roles with audit.view see anything). */
class SupabaseAdminActivityRepository @Inject constructor(
    private val rest: AdminRestClient,
) : AdminActivityRepository {
    override suspend fun page(beforeId: Long?, limit: Int): AdminResult<List<AuditEntry>> {
        val older = beforeId?.let { "&id=lt.$it" }.orEmpty()
        val query = "audit_log?select=id,at,actor_email,table_name,label,action,changes&order=id.desc&limit=$limit$older"
        return when (val result = rest.get(query)) {
            is AdminResult.Ok -> try {
                AdminResult.Ok(rest.json.decodeFromString(ListSerializer(AuditDto.serializer()), result.value).map { it.toModel() })
            } catch (e: kotlinx.serialization.SerializationException) {
                AdminResult.Failed(AdminError.SERVER)
            } catch (e: IllegalArgumentException) {
                AdminResult.Failed(AdminError.SERVER)
            }
            is AdminResult.Failed -> result
        }
    }
}
