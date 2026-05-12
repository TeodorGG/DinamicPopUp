package com.tudordeviza.notificationsdk.domain.repository

import com.tudordeviza.notificationsdk.domain.model.Notification
import kotlinx.coroutines.flow.Flow

interface NotificationRepository {
    fun observe(): Flow<Result<Notification>>
    suspend fun acknowledgeNotification(id: String): Result<Unit>
}
