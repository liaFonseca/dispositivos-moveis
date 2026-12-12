package com.grupo.trilhos.model

/** Categoria do sítio visitado. O nome (ex.: "MONTANHA") é o valor enviado para o backend. */
enum class Category(val label: String) {
    MONTANHA("Montanha"),
    PRAIA("Praia"),
    CIDADE("Cidade"),
    TRILHO("Trilho"),
    NATUREZA("Natureza"),
    MONUMENTO("Monumento");

    companion object {
        fun fromApi(value: String?): Category =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: NATUREZA
    }
}

/** Tipo de conteúdo publicado (requisito: "contents must be categorized by content type"). */
enum class ContentType(val label: String) {
    FOTO("Foto"),
    CAMINHADA("Caminhada"),
    CORRIDA("Corrida"),
    MIRADOURO("Miradouro");

    /** Caminhadas e corridas têm distância, tempo e pace. */
    val isActivity: Boolean get() = this == CAMINHADA || this == CORRIDA

    companion object {
        fun fromApi(value: String?): ContentType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: FOTO
    }
}

/** Dificuldade para percorrer o trilho */
enum class Difficulty (val label: String) {
    DIFICIL("Difícil"),
    MEDIO("Médio"),
    FACIL("Fácil");

    companion object {
        fun fromApi(value: String?): Difficulty =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: FACIL
    }
}

/** Ordenação dos conteúdos (requisito: sortable by date, rating, interactions...). */
enum class SortOrder(val label: String, val apiValue: String) {
    POPULAR("Populares", "popular"),
    RECENT("Mais recentes", "date"),
    RATING("Melhor avaliados", "rating"),
    INTERACTIONS("Mais interações", "interactions"),
}
