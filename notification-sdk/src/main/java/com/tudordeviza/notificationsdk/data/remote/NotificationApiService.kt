package com.tudordeviza.notificationsdk.data.remote

import retrofit2.http.POST
import retrofit2.http.Path

interface NotificationApiService {
    @POST("notifications/{id}/ack")
    suspend fun acknowledgeNotification(@Path("id") id: String)
}
