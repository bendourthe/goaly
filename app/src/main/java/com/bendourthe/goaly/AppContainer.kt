package com.bendourthe.goaly

import android.content.Context
import java.time.Clock

/**
 * Builds every app-wide object once (manual dependency injection, MileStone pattern).
 * Later phases add the database, repositories, and use cases as `by lazy` members.
 * Every class that reads time receives [clock], so tests can control "now".
 */
class AppContainer(
    @Suppress("unused") private val context: Context,
    val clock: Clock = Clock.systemDefaultZone(),
)
