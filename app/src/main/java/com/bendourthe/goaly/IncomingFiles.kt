package com.bendourthe.goaly

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A Goaly file received from the share sheet or an "open with" intent, read into memory right
 * away (the sender's URI grant is temporary) and held until the user opens or dismisses it.
 */
class IncomingFiles {
    private val _pending = MutableStateFlow<ByteArray?>(null)
    val pending: StateFlow<ByteArray?> = _pending.asStateFlow()

    fun offer(bytes: ByteArray) {
        _pending.value = bytes
    }

    fun clear() {
        _pending.value = null
    }
}
