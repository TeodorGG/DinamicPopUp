package com.tudordeviza.notificationsdk.domain.model

import java.time.Instant

data class Notification(
    val id: String,
    val title: String,
    val message: String,
    val cta: Cta,
    val expiresAt: Instant
)
