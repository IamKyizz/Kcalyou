package com.kyizz.kcalyou.util

import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/**
 * Exception dont le message est rédigé pour être affiché tel quel à l'utilisateur.
 */
open class UserFacingException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * L'erreur signifie « pas de connexion Internet » (hôte introuvable, réseau coupé).
 * Dépend de la plateforme : UnknownHostException sur Android, NSURLError sur iOS.
 */
internal expect fun Throwable.isNoConnection(): Boolean

/** Convertit n'importe quelle erreur en message clair, en français, affichable dans une Snackbar. */
fun Throwable.toUserMessage(): String = when {
    this is UserFacingException -> message ?: "Une erreur est survenue."
    isNoConnection() -> "Pas de connexion Internet. Vérifie ton réseau puis réessaie."
    this is HttpRequestTimeoutException || this is SocketTimeoutException || this is ConnectTimeoutException ->
        "Le service d'analyse met trop de temps à répondre. Réessaie dans un instant."
    this is IOException -> "Erreur réseau : ${message ?: "connexion interrompue"}."
    this is CancellationException -> "Analyse annulée."
    else -> "Une erreur inattendue est survenue (${this::class.simpleName})."
}
