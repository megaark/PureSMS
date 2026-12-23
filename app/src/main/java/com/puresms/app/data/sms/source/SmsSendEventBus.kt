package com.puresms.app.data.sms.source

import com.puresms.app.data.sms.model.SmsSendUpdate
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

object SmsSendEventBus {
    private val mutableEvents = MutableSharedFlow<SmsSendUpdate>(extraBufferCapacity = 32)
    val events = mutableEvents.asSharedFlow()

    fun publish(update: SmsSendUpdate) {
        mutableEvents.tryEmit(update)
    }
}
