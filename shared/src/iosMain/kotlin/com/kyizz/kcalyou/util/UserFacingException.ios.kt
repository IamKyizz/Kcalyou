package com.kyizz.kcalyou.util

import io.ktor.client.engine.darwin.DarwinHttpRequestException
import platform.Foundation.NSURLErrorCannotFindHost
import platform.Foundation.NSURLErrorDNSLookupFailed
import platform.Foundation.NSURLErrorDomain
import platform.Foundation.NSURLErrorNetworkConnectionLost
import platform.Foundation.NSURLErrorNotConnectedToInternet

internal actual fun Throwable.isNoConnection(): Boolean =
    generateSequence(this) { it.cause }.take(5).any { error ->
        val ns = (error as? DarwinHttpRequestException)?.origin ?: return@any false
        ns.domain == NSURLErrorDomain && ns.code in setOf(
            NSURLErrorNotConnectedToInternet,
            NSURLErrorCannotFindHost,
            NSURLErrorDNSLookupFailed,
            NSURLErrorNetworkConnectionLost
        )
    }
