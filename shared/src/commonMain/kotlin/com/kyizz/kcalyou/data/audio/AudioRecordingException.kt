package com.kyizz.kcalyou.data.audio

import com.kyizz.kcalyou.util.UserFacingException

/** Erreur d'enregistrement vocal, avec un message affichable. */
class AudioRecordingException(message: String, cause: Throwable? = null) :
    UserFacingException(message, cause)
