package com.satisebika.hardware.core.data

import com.satisebika.hardware.core.data.remote.SupabaseConfig
import com.satisebika.hardware.core.data.remote.SupabaseRestClient
import com.satisebika.hardware.core.domain.ContentChanges
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Listens to public.content_version through Supabase Realtime (a websocket speaking the
 * Phoenix channel protocol). Each time an admin saves something the row's version goes up
 * and the new number arrives here within a second or two.
 *
 * If the live connection can't be made or drops, it reads the version over plain HTTP and
 * tries again with a growing pause (2 s up to [MAX_BACKOFF_MS]), so a phone on a weak
 * signal still catches up.
 */
@Singleton
class RealtimeContentChanges @Inject constructor(
    private val config: SupabaseConfig,
    private val rest: SupabaseRestClient,
    client: OkHttpClient,
) : ContentChanges {

    private val socketClient = client.newBuilder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(PING_SECONDS, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    override fun versions(): Flow<Long> = channelFlow {
        if (!config.isConfigured) return@channelFlow
        var backoff = MIN_BACKOFF_MS
        while (isActive) {
            // A plain read first: it catches anything missed while the app was away or offline.
            try {
                rest.fetchContentVersion()?.let { send(it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Offline or a server hiccup: the live connection below will fail too, then we wait.
            }
            val joined = listen { version -> trySend(version) }
            if (joined) backoff = MIN_BACKOFF_MS
            delay(backoff)
            backoff = (backoff * 2).coerceAtMost(MAX_BACKOFF_MS)
        }
    }.distinctUntilChanged()

    /** One live session. Returns when the connection closes; true if the server had accepted us. */
    private suspend fun listen(onVersion: (Long) -> Unit): Boolean = coroutineScope {
        val closed = CompletableDeferred<Boolean>()
        val joined = AtomicBoolean(false)
        val socket = socketClient.newWebSocket(
            Request.Builder().url(socketUrl()).build(),
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    webSocket.send(joinMessage())
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    val message = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return
                    when (message.string("event")) {
                        "phx_reply" -> if (message.string("ref") == JOIN_REF) {
                            val status = (message["payload"] as? JsonObject)?.string("status")
                            if (status == "ok") joined.set(true) else webSocket.close(NORMAL_CLOSE, null)
                        }
                        "postgres_changes" -> versionFrom(message)?.let(onVersion)
                        "phx_error", "phx_close" -> webSocket.close(NORMAL_CLOSE, null)
                    }
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(NORMAL_CLOSE, null)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    closed.complete(joined.get())
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    closed.complete(joined.get())
                }
            },
        )
        val heartbeat = launch {
            var ref = 2
            while (isActive) {
                delay(HEARTBEAT_MS)
                if (!socket.send(heartbeatMessage(ref++))) break
            }
        }
        try {
            closed.await()
        } finally {
            heartbeat.cancel()
            socket.cancel()
        }
    }

    private fun socketUrl(): String {
        val base = config.url.trimEnd('/').replaceFirst("https://", "wss://")
        return "$base/realtime/v1/websocket?apikey=${config.publishableKey}&vsn=1.0.0"
    }

    private fun joinMessage(): String {
        // A legacy anon key is a JWT and doubles as the access token; a publishable key is not one.
        val token = config.publishableKey.takeIf { it.count { c -> c == '.' } == 2 }
        val tokenPart = token?.let { ""","access_token":"$it"""" }.orEmpty()
        return """{"topic":"$TOPIC","event":"phx_join","ref":"$JOIN_REF","join_ref":"$JOIN_REF",""" +
            """"payload":{"config":{"broadcast":{"self":false},"presence":{"key":""},""" +
            """"postgres_changes":[{"event":"*","schema":"public","table":"content_version"}]}$tokenPart}}"""
    }

    private fun heartbeatMessage(ref: Int) =
        """{"topic":"phoenix","event":"heartbeat","payload":{},"ref":"$ref"}"""

    private fun versionFrom(message: JsonObject): Long? {
        val data = (message["payload"] as? JsonObject)?.get("data") as? JsonObject ?: return null
        val record = data["record"] as? JsonObject ?: return null
        return record["version"]?.jsonPrimitive?.longOrNull
    }

    private fun JsonObject.string(key: String): String? = this[key]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }

    private companion object {
        const val TOPIC = "realtime:content"
        const val JOIN_REF = "1"
        const val NORMAL_CLOSE = 1000
        const val HEARTBEAT_MS = 25_000L
        const val PING_SECONDS = 20L
        const val MIN_BACKOFF_MS = 2_000L
        const val MAX_BACKOFF_MS = 30_000L
    }
}
