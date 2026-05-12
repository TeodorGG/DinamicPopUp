package com.tudordeviza.notificationsdk.presentation.mvi

import com.tudordeviza.notificationsdk.domain.model.Notification

data class NotificationState(
    val isLoading: Boolean = false,
    val activeNotification: Notification? = null,
    val error: String? = null
)
