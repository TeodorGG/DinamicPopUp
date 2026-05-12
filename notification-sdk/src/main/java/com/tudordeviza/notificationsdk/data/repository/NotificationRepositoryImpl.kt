package com.tudordeviza.notificationsdk.data.repository

import android.util.Log
import com.google.gson.Gson
import com.tudordeviza.notificationsdk.data.remote.NotificationApiService
import com.tudordeviza.notificationsdk.data.remote.dto.NotificationDto
import com.tudordeviza.notificationsdk.domain.model.Cta
import com.tudordeviza.notificationsdk.domain.model.Notification
import com.tudordeviza.notificationsdk.domain.repository.NotificationRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.time.Instant
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

class NotificationRepositoryImpl(
    private val api: NotificationApiService,
    private val okHttpClient: OkHttpClient,
    private val wsUrl: String
) : NotificationRepository {

    private val tag = "NotifSDK.Repo"
    private val gson = Gson()

    private val ackedIds: MutableSet<String> = Collections.newSetFromMap(ConcurrentHashMap())

    private var retryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var retryJob: Job? = null

    @Volatile private var activeWebSocket: WebSocket? = null
    @Volatile private var shouldReconnect = false

    private val _incoming = MutableSharedFlow<Result<Notification>>(extraBufferCapacity = 64)

    override fun observe(): Flow<Result<Notification>> {
        shouldReconnect = true
        openWebSocket()
        return _incoming.filter { result ->
            result.isFailure || result.getOrThrow().id !in ackedIds
        }
    }

    fun disconnect() {
        shouldReconnect = false
        retryJob?.cancel()
        retryScope.cancel()
        retryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        activeWebSocket?.close(1000, null)
        activeWebSocket = null
        Log.d(tag, "disconnected")
    }

    private fun openWebSocket() {
        val request = Request.Builder().url(wsUrl).build()
        activeWebSocket = okHttpClient.newWebSocket(request, wsListener)
        Log.d(tag, "WebSocket connecting → $wsUrl")
    }

    private val wsListener = object : WebSocketListener() {
        override fun onOpen(ws: WebSocket, response: Response) {
            Log.d(tag, "WebSocket open")
        }

        override fun onMessage(ws: WebSocket, text: String) {
            Log.d(tag, "WS message: $text")
            val result = runCatching {
                gson.fromJson(text, NotificationDto::class.java).toDomain()
            }
            _incoming.tryEmit(result)
        }

        override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
            Log.e(tag, "WS failure: ${t.message}")
            _incoming.tryEmit(Result.failure(t))
            if (shouldReconnect) {
                retryJob?.cancel()
                retryJob = retryScope.launch {
                    delay(3_000)
                    if (shouldReconnect) openWebSocket()
                }
            }
        }

        override fun onClosed(ws: WebSocket, code: Int, reason: String) {
            Log.d(tag, "WS closed: $reason")
        }
    }

    override suspend fun acknowledgeNotification(id: String): Result<Unit> {
        ackedIds.add(id)
        return runCatching {
            Log.d(tag, "ack: $id")
            api.acknowledgeNotification(id)
        }.also { result ->
            if (result.isFailure) {
                Log.e(tag, "ack failed for $id, kept in local ackedIds to prevent re-display")
            }
        }
    }

    private fun NotificationDto.toDomain() = Notification(
        id = id,
        title = title,
        message = message,
        cta = Cta(label = cta.label, deeplink = cta.deeplink),
        expiresAt = Instant.parse(expiresAt)
    )
}
