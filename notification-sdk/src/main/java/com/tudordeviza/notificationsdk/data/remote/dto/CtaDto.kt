package com.tudordeviza.notificationsdk.data.remote.dto

import com.google.gson.annotations.SerializedName

data class CtaDto(
    @SerializedName("label") val label: String,
    @SerializedName("deeplink") val deeplink: String
)
