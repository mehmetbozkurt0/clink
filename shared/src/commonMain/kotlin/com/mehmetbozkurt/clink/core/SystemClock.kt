package com.mehmetbozkurt.clink.core

import kotlin.time.Clock
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
internal fun systemNow(): Long = Clock.System.now().toEpochMilliseconds()
