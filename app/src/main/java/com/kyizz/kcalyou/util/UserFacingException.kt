package com.kyizz.kcalyou.util

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlin.coroutines.cancellation.CancellationException

/**
 * Exception dont le message est rédigé pour être affiché tel quel à l'utilisateur.
 */
open class UserFacingException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Convertit n'importe quelle erreur en message clair, en français, affichable dans une Snackbar. */
fun Throwable.toUserMessage(): String = when (this) {
    is UserFacingException -> message ?: "Une erreur est survenue."
    is UnknownHostException -> "Pas de connexion Internet. Vérifie ton réseau puis réessaie."
    is SocketTimeoutException -> "Le service d'analyse met trop de temps à répondre. Réessaie dans un instant."
    is IOException -> "Erreur réseau : ${localizedMessage ?: "connexion interrompue"}."
    is SecurityException -> "Permission refusée. Autorise l'accès dans les réglages de l'application."
    is CancellationException -> "Analyse annulée."
    else -> "Une erreur inattendue est survenue (${javaClass.simpleName})."
}
