package com.tudordeviza.notificationsdk.data.remote.dto

import com.google.gson.annotations.SerializedName

data class NotificationDto(
    @SerializedName("id") val id: String,
    @SerializedName("title") val title: String,
    @SerializedName("message") val message: String,
    @SerializedName("cta") val cta: CtaDto,
    @SerializedName("expiresAt") val expiresAt: String
)
