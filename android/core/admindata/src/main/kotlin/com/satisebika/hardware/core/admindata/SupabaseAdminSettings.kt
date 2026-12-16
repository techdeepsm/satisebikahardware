package com.satisebika.hardware.core.admindata

import com.satisebika.hardware.core.data.remote.FeatureFlagDto
import com.satisebika.hardware.core.data.remote.Mappers
import com.satisebika.hardware.core.data.remote.Mappers.toFlags
import com.satisebika.hardware.core.data.remote.Mappers.toModel
import com.satisebika.hardware.core.data.remote.StoreSettingsDto
import com.satisebika.hardware.core.domain.AdminFeaturesRepository
import com.satisebika.hardware.core.domain.AdminSettingsRepository
import com.satisebika.hardware.core.domain.SettingsRules
import com.satisebika.hardware.core.model.AdminError
import com.satisebika.hardware.core.model.AdminResult
import com.satisebika.hardware.core.model.FeatureFlag
import com.satisebika.hardware.core.model.StoreSettings
import com.satisebika.hardware.core.model.StoreSettingsDraft
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import java.net.URLEncoder
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/** The shop's settings row (id 1), read and changed with the admin's token. */
class SupabaseAdminSettingsRepository @Inject constructor(
    private val rest: AdminRestClient,
) : AdminSettingsRepository {

    override suspend fun settings(): AdminResult<StoreSettings> = first(rest.get("store_settings?select=*&id=eq.1"))

    override suspend fun save(draft: StoreSettingsDraft): AdminResult<StoreSettings> {
        val body = buildJsonObject {
            put("name_bn", JsonPrimitive(draft.nameBn.trim()))
            put("name_en", JsonPrimitive(draft.nameEn.trim()))
            put("tagline_bn", JsonPrimitive(draft.taglineBn.trim()))
            put("tagline_en", JsonPrimitive(draft.taglineEn.trim()))
            put("address_bn", JsonPrimitive(draft.addressBn.trim()))
            put("address_en", JsonPrimitive(draft.addressEn.trim()))
            put("phone", JsonPrimitive(SettingsRules.normalisePhone(draft.phone) ?: draft.phone.trim()))
            put("whatsapp", JsonPrimitive(SettingsRules.normalisePhone(draft.whatsapp) ?: draft.whatsapp.trim()))
            put(
                "weekly_hours",
                buildJsonObject {
                    DayOfWeek.entries.forEach { day ->
                        val shifts = draft.weeklyHours[day].orEmpty().sortedBy { it.start }
                        if (shifts.isNotEmpty()) {
                            put(
                                day.name,
                                buildJsonArray {
                                    shifts.forEach { shift ->
                                        add(
                                            buildJsonObject {
                                                put("start", JsonPrimitive(shift.start.format(TIME)))
                                                put("end", JsonPrimitive(shift.end.format(TIME)))
                                            },
                                        )
                                    }
                                },
                            )
                        }
                    }
                },
            )
            put("holidays", JsonArray(draft.holidays.distinct().sorted().map { JsonPrimitive(it.toString()) }))
            put("logo_url", draft.logoUrl?.takeIf { it.isNotBlank() }?.let(::JsonPrimitive) ?: JsonNull)
            put("default_language", JsonPrimitive(draft.defaultLanguage.code))
            put("theme", JsonPrimitive(draft.theme.code))
        }
        return first(rest.update("store_settings", "id=eq.1", body.toString()))
    }

    override suspend fun setClosedToday(date: LocalDate?): AdminResult<Unit> {
        val value = date?.let { "\"$it\"" } ?: "null"
        return when (val result = rest.update("store_settings", "id=eq.1", """{"closed_today_date":$value}""")) {
            is AdminResult.Ok -> AdminResult.Ok(Unit)
            is AdminResult.Failed -> result
        }
    }

    private fun first(result: AdminResult<String>): AdminResult<StoreSettings> = when (result) {
        is AdminResult.Failed -> result
        is AdminResult.Ok -> runCatching {
            Mappers.json.decodeFromString(ListSerializer(StoreSettingsDto.serializer()), result.value).first().toModel()
        }.getOrNull()?.let { AdminResult.Ok(it) } ?: AdminResult.Failed(AdminError.SERVER)
    }

    private companion object {
        val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}

/** Feature switches for the Owner's Features screen. */
class SupabaseAdminFeaturesRepository @Inject constructor(
    private val rest: AdminRestClient,
) : AdminFeaturesRepository {

    override suspend fun flags(): AdminResult<List<FeatureFlag>> =
        when (val result = rest.get("feature_flags?select=key,enabled,min_app_version,options&order=key.asc")) {
            is AdminResult.Failed -> result
            is AdminResult.Ok -> runCatching {
                Mappers.json.decodeFromString(ListSerializer(FeatureFlagDto.serializer()), result.value).toFlags().flags.values.toList()
            }.getOrNull()?.let { AdminResult.Ok(it) } ?: AdminResult.Failed(AdminError.SERVER)
        }

    override suspend fun setEnabled(key: String, enabled: Boolean): AdminResult<Unit> =
        when (val result = rest.update("feature_flags", "key=eq.${URLEncoder.encode(key, "UTF-8")}", """{"enabled":$enabled}""")) {
            is AdminResult.Ok -> AdminResult.Ok(Unit)
            is AdminResult.Failed -> result
        }
}
