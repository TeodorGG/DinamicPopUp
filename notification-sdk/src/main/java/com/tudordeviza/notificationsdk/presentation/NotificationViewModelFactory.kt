package com.tudordeviza.notificationsdk.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.tudordeviza.notificationsdk.domain.usecase.AcknowledgeNotificationUseCase
import com.tudordeviza.notificationsdk.domain.usecase.ObserveNotificationsUseCase

internal class NotificationViewModelFactory(
    private val observeUseCase: ObserveNotificationsUseCase,
    private val ackUseCase: AcknowledgeNotificationUseCase
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return NotificationViewModel(observeUseCase, ackUseCase) as T
    }
}
