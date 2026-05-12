package com.tudordeviza.notificationsdk.presentation

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tudordeviza.notificationsdk.domain.model.Notification
import com.tudordeviza.notificationsdk.domain.usecase.AcknowledgeNotificationUseCase
import com.tudordeviza.notificationsdk.domain.usecase.ObserveNotificationsUseCase
import com.tudordeviza.notificationsdk.presentation.mvi.NotificationEffect
import com.tudordeviza.notificationsdk.presentation.mvi.NotificationIntent
import com.tudordeviza.notificationsdk.presentation.mvi.NotificationState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class NotificationViewModel(
    private val observeUseCase: ObserveNotificationsUseCase,
    private val ackUseCase: AcknowledgeNotificationUseCase
) : ViewModel() {

    private val tag = "NotifSDK.VM"

    private val _state = MutableStateFlow(NotificationState())
    val state: StateFlow<NotificationState> = _state.asStateFlow()

    private val _effects = MutableSharedFlow<NotificationEffect>(extraBufferCapacity = 1)
    val effects: SharedFlow<NotificationEffect> = _effects.asSharedFlow()

    private val queue = ArrayDeque<Notification>()
    private var connectJob: Job? = null

    fun processIntent(intent: NotificationIntent) {
        Log.d(tag, "intent: $intent")
        when (intent) {
            is NotificationIntent.Connect    -> connect()
            is NotificationIntent.Disconnect -> disconnect()
            is NotificationIntent.Dismiss    -> dismiss(intent.notificationId)
            is NotificationIntent.Confirm    -> confirm(intent.notificationId, intent.deeplink)
        }
    }

    private fun connect() {
        if (connectJob?.isActive == true) return
        connectJob = viewModelScope.launch {
            observeUseCase().collect { result ->
                result
                    .onSuccess { notification ->
                        Log.d(tag, "received: ${notification.id}")
                        enqueue(notification)
                    }
                    .onFailure { err ->
                        Log.e(tag, "stream error: ${err.message}")
                        _state.update { it.copy(error = err.message) }
                    }
            }
        }
    }

    private fun disconnect() {
        connectJob?.cancel()
        connectJob = null
        queue.clear()
    }

    private fun enqueue(notification: Notification) {
        val alreadyActive = _state.value.activeNotification?.id == notification.id
        val alreadyQueued = queue.any { it.id == notification.id }
        if (alreadyActive || alreadyQueued) {
            Log.d(tag, "duplicate ignored: ${notification.id}")
            return
        }
        if (_state.value.activeNotification == null) {
            _state.update { it.copy(activeNotification = notification, error = null) }
        } else {
            queue.addLast(notification)
        }
    }

    private fun showNext() {
        _state.update { it.copy(activeNotification = queue.removeFirstOrNull()) }
    }

    private fun dismiss(notificationId: String) {
        viewModelScope.launch {
            ackUseCase(notificationId)
            showNext()
        }
    }

    private fun confirm(notificationId: String, deeplink: String) {
        viewModelScope.launch {
            ackUseCase(notificationId)
            showNext()
            _effects.emit(NotificationEffect.OpenDeepLink(deeplink))
        }
    }

    override fun onCleared() {
        super.onCleared()
        disconnect()
    }
}
