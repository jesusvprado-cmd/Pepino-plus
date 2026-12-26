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
        private val vosotrosVerb = Regex("^\\p{L}+(áis|éis)$")
        private val tag = Regex("<[^>]*>|\\{[^}]*\\}")
        private val word = Regex("\\p{L}+")

        fun detect(text: String): SpanishVariant {
            var castilian = 0
            var latin = 0
            word.findAll(tag.replace(text, " ").lowercase()).forEach { m ->
                val w = m.value
                when {
                    w in castilianWords || vosotrosVerb.matches(w) -> castilian++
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
    }
}
