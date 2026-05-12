package com.tudordeviza.notificationsdk.domain.usecase

import com.tudordeviza.notificationsdk.domain.model.Notification
import com.tudordeviza.notificationsdk.domain.repository.NotificationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import java.time.Instant

class ObserveNotificationsUseCase(private val repository: NotificationRepository) {
    operator fun invoke(): Flow<Result<Notification>> = repository.observe()
        .filter { result ->
            result.isFailure || result.getOrThrow().expiresAt.isAfter(Instant.now())
        }
}
