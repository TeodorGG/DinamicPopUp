package com.tudordeviza.notificationsdk.domain.usecase

import com.tudordeviza.notificationsdk.domain.repository.NotificationRepository

class AcknowledgeNotificationUseCase(private val repository: NotificationRepository) {
    suspend operator fun invoke(id: String): Result<Unit> {
        return repository.acknowledgeNotification(id)
    }
}
