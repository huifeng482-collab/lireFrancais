package com.lecrit.frenchreader.util

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

enum class PageTurnDirection {
    PREVIOUS,
    NEXT
}

/**
 * 实体翻页键（音量键 / PageUp / PageDown）分发器，供墨水屏设备与蓝牙翻页器使用。
 */
class PageTurnKeyDispatcher {
    private val _events = MutableSharedFlow<PageTurnDirection>(extraBufferCapacity = 4)
    val events: SharedFlow<PageTurnDirection> = _events.asSharedFlow()

    @Volatile
    var enabled: Boolean = false

    fun dispatch(direction: PageTurnDirection) {
        if (enabled) {
            _events.tryEmit(direction)
        }
    }
}
