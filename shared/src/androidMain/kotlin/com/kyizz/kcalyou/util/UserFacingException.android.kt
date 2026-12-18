package com.kyizz.kcalyou.util

import java.net.UnknownHostException

internal actual fun Throwable.isNoConnection(): Boolean =
    generateSequence(this) { it.cause }.take(5).any { it is UnknownHostException }
