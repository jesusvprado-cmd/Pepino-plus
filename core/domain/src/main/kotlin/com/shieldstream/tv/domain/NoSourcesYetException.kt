package com.shieldstream.tv.domain

/** No es un fallo: el título aún no tiene ficha en IMDb y sin ella ningún buscador lo encuentra. [message] ya se puede enseñar. */
class NoSourcesYetException(override val message: String) : IllegalStateException(message)
