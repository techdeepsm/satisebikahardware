package com.satisebika.hardware.core.data

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.satisebika.hardware.core.data.local.OutboxDao
import com.satisebika.hardware.core.data.local.PendingEnquiryEntity
import com.satisebika.hardware.core.data.remote.EnquiryDto
import com.satisebika.hardware.core.data.remote.InsertOutcome
import com.satisebika.hardware.core.data.remote.SupabaseConfig
import com.satisebika.hardware.core.data.remote.SupabaseRestClient
import com.satisebika.hardware.core.domain.EnquiryRepository
import com.satisebika.hardware.core.model.Enquiry
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.time.Instant
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Enquiries go into the on-phone outbox first, then to Supabase. If the phone is offline,
 * WorkManager sends them once it is back online, even after the app is closed or the phone restarts.
 */
@Singleton
class OutboxEnquiryRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: OutboxDao,
    private val client: SupabaseRestClient,
    private val config: SupabaseConfig,
) : EnquiryRepository {
    private val sending = Mutex()

    override suspend fun submit(enquiry: Enquiry): Boolean {
        dao.insert(enquiry.toEntity())
        // One quick try so a customer with data sees "sent" straight away; otherwise the worker takes over.
        withTimeoutOrNull(QUICK_TRY_MILLIS) { sendPending() }
        val sent = dao.find(enquiry.id) == null
        if (!sent) requestSend()
        return sent
    }

    override fun observeWaitingCount(): Flow<Int> = dao.observeCount()

    /** False in a build made without the Supabase settings: enquiries then wait until an updated app is installed. */
    val canSend: Boolean get() = config.isConfigured

    override fun requestSend() {
        val request = OneTimeWorkRequestBuilder<EnquirySendWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }

    /**
     * Sends every waiting enquiry, oldest first. Returns true when none is left to retry.
     * An enquiry the server refuses for good (it breaks a rule) is dropped so it can't block the rest.
     */
    suspend fun sendPending(): Boolean = sending.withLock {
        if (!config.isConfigured) return@withLock false
        for (pending in dao.pending()) {
            val outcome = try {
                client.insert(TABLE, pending.toDto(), EnquiryDto.serializer())
            } catch (offline: IOException) {
                return@withLock false
            }
            when (outcome) {
                InsertOutcome.STORED, InsertOutcome.REJECTED -> dao.delete(pending.id)
                InsertOutcome.RETRY -> {
                    dao.countAttempt(pending.id)
                    return@withLock false
                }
            }
        }
        true
    }

    private companion object {
        const val TABLE = "enquiries"
        const val WORK_NAME = "send-enquiries"
        const val QUICK_TRY_MILLIS = 8_000L
    }
}

/** Runs [OutboxEnquiryRepository.sendPending] when the phone is online, retrying with back-off. */
class EnquirySendWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun outbox(): OutboxEnquiryRepository
    }

    override suspend fun doWork(): Result {
        val outbox = EntryPointAccessors.fromApplication(applicationContext, Dependencies::class.java).outbox()
        if (!outbox.canSend) return Result.success()
        return if (outbox.sendPending()) Result.success() else Result.retry()
    }
}

internal fun Enquiry.toEntity() = PendingEnquiryEntity(
    id = id,
    name = name,
    phone = phone,
    productId = productId,
    productName = productName,
    quantity = quantity,
    message = message,
    callbackTime = callbackTime.id,
    language = language.code,
    createdAtMillis = createdAtMillis,
)

internal fun PendingEnquiryEntity.toDto() = EnquiryDto(
    id = id,
    name = name,
    phone = phone,
    productId = productId,
    productName = productName,
    quantity = quantity,
    message = message,
    callbackTime = callbackTime,
    language = language,
    createdOnDevice = Instant.ofEpochMilli(createdAtMillis).toString(),
)
