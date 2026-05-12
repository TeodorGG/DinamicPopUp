package com.tudordeviza.notificationsdk.presentation.mvi

sealed class NotificationIntent {
    data object Connect : NotificationIntent()
    data object Disconnect : NotificationIntent()
    data class Dismiss(val notificationId: String) : NotificationIntent()
    data class Confirm(val notificationId: String, val deeplink: String) : NotificationIntent()
}
