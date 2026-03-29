package com.example.roaddamageapp.util

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

data class BanInfo(
    val isPermanent: Boolean,
    val banUntilMs: Long? = null,
    val reason: String? = null,
    val falseReportCount: Int = 0
)

/**
 * App-wide event bus for ban/suspension events.
 * [com.example.roaddamageapp.data.remote.BanCheckInterceptor] emits here when a
 * 403 USER_BANNED response is received. MainActivity collects and navigates to BanScreen.
 */
@Singleton
class BanEventBus @Inject constructor() {
    private val _banEvents = MutableSharedFlow<BanInfo>(extraBufferCapacity = 1)
    val banEvents: SharedFlow<BanInfo> = _banEvents.asSharedFlow()

    fun tryEmit(info: BanInfo) {
        _banEvents.tryEmit(info)
    }
}
