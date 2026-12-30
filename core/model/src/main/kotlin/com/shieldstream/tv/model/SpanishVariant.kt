package com.shieldstream.tv.model

/**
 * Castellano o latino, leído del propio texto del subtítulo: las webs marcan casi todo como «es» y quien lo sube pone
 * lo que quiere. Al hablar a varios, el castellano usa «vosotros», «os» y verbos en -áis/-éis; el latino, «ustedes».
 * Más algunas palabras que solo se usan en un lado.
 */
enum class SpanishVariant { CASTILIAN, LATIN, UNKNOWN;

    companion object {
        private val castilianWords = setOf(
            "vosotros", "vosotras", "os", "vuestro", "vuestra", "vuestros", "vuestras",
            "sois", "vais", "estáis", "habéis", "tenéis", "podéis", "queréis", "sabéis", "hacéis", "decís",
            "ordenador", "móvil", "coche", "coches", "gilipollas", "joder", "hostia", "coño", "chaval", "gafas", "zumo",
        )
        private val latinWords = setOf(
            "ustedes", "computadora", "celular", "carro", "carros", "lentes", "jugo", "manejar", "platicar",
            "ahorita", "chamaco", "güey", "wey", "pinche", "chingados", "chingada", "chévere", "boludo", "pibe",
            "mesero", "alberca", "apúrate", "apúrense", "pendejo", "pendeja", "vos",
        )
        private val tag = Regex("<[^>]*>|\\{[^}]*\\}")

        fun detect(text: String): SpanishVariant {
            var castilian = 0
            var latin = 0
            forEachWord(tag.replace(text, " ").lowercase()) { w ->
                when {
                    w in castilianWords || isVosotrosVerb(w) -> castilian++
                    w in latinWords -> latin++
                }
            }
            return when {
                // Un castellano casi nunca dice «ustedes» ni «computadora»: varias marcas latinas sin apenas vosotros.
                latin >= 4 && latin > castilian * 3 -> LATIN
                castilian >= 3 -> CASTILIAN
                else -> UNKNOWN
            }
        }

        private fun isVosotrosVerb(word: String) = word.length > 3 && (word.endsWith("áis") || word.endsWith("éis"))

        /**
         * Letra a letra y no con `Regex.findAll`: en Android cada resultado de `findAll` guarda su propia copia del texto
         * entero fuera de la memoria de Java. Con un subtítulo de película eran más de 1 GB y la tele cerraba la app.
         */
        private inline fun forEachWord(text: String, action: (String) -> Unit) {
            var start = -1
            for (i in 0..text.length) {
                val letter = i < text.length && text[i].isLetter()
                if (letter && start < 0) start = i
                if (!letter && start >= 0) {
                    action(text.substring(start, i))
                    start = -1
                }
            }
        }
    }
}
