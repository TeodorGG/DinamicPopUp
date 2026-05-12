package com.tudordeviza.notificationsdk.presentation.mvi

sealed class NotificationEffect {
    data class OpenDeepLink(val url: String) : NotificationEffect()
}
