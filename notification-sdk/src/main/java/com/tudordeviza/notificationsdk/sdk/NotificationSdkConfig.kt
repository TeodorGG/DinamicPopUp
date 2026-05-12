package com.tudordeviza.notificationsdk.sdk

data class NotificationSdkConfig(
    val baseUrl: String,
    val onDeepLink: (String) -> Unit
) {
    internal val wsUrl: String = baseUrl
        .replace(Regex("^http"), "ws")
        .trimEnd('/') + "/ws"
}
