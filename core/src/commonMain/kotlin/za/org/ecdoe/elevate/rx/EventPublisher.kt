package za.org.ecdoe.elevate.rx

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

interface EventPublisher {
    val events: SharedFlow<DomainEvent>
    suspend fun publish(event: DomainEvent)
}

class DefaultEventPublisher(
    extraBufferCapacity: Int = 64,
) : EventPublisher {
    private val _events = MutableSharedFlow<DomainEvent>(extraBufferCapacity = extraBufferCapacity)
    override val events: SharedFlow<DomainEvent> = _events.asSharedFlow()

    override suspend fun publish(event: DomainEvent) {
        _events.emit(event)
    }
}
