package com.grupo.trilhos.data.fake

import com.grupo.trilhos.model.AppNotification
import com.grupo.trilhos.model.Category
import com.grupo.trilhos.model.Comment
import com.grupo.trilhos.model.ContentType
import com.grupo.trilhos.model.Difficulty
import com.grupo.trilhos.model.FavoriteList
import com.grupo.trilhos.model.Message
import com.grupo.trilhos.model.Post
import com.grupo.trilhos.model.User

/**
 * Dados falsos em memória (como o InMemoryTaskRepository do Lab 4).
 * Servem para cada pessoa trabalhar nos ecrãs ANTES de o seu serviço do backend estar pronto.
 * Ligam-se/desligam-se com USE_FAKE_DATA em app/build.gradle.kts.
 * Login de teste: username "andre", "marta" ou "rui" (qualquer password).
 */
object FakeData {

    private const val DAY = 24 * 60 * 60 * 1000L
    private val now = System.currentTimeMillis()

    val users = mutableListOf(
        User("u1", "andre", "Caminhadas ao fim de semana no Norte.", listOf(Category.MONTANHA, Category.TRILHO), followers = 12, following = 8),
        User("u2", "marta", "Praias e pôr do sol.", listOf(Category.PRAIA, Category.NATUREZA), followers = 30, following = 15),
        User("u3", "rui", "Cidades, monumentos e boa comida.", listOf(Category.CIDADE, Category.MONUMENTO), followers = 5, following = 20),
    )

    /** ids de quem o utilizador segue: followsByUser["u1"] = {"u2"} */
    val followsByUser = mutableMapOf(
        "u1" to mutableSetOf("u2"),
        "u2" to mutableSetOf("u1", "u3"),
        "u3" to mutableSetOf<String>(),
    )

    val posts = mutableListOf(
        Post("p1", "u1", "andre", "Trilho dos Currais", "Subida dura mas a vista compensa.", Category.TRILHO, ContentType.CAMINHADA,
            "https://picsum.photos/seed/geres/800/600", 41.73, -8.15, "Gerês, Portugal", 8200.0, 9930, now - 1 * DAY,
            ratingAvg = 4.6, ratingCount = 14, views = 320, commentsCount = 6, likes = 41, difficulty = Difficulty.DIFICIL),
        Post("p2", "u2", "marta", "Praia da Ursa", "Melhor pôr do sol de Sintra.", Category.PRAIA, ContentType.FOTO,
            "https://picsum.photos/seed/ursa/800/600", 38.79, -9.49, "Sintra, Portugal", null, null, now - 2 * DAY,
            ratingAvg = 4.9, ratingCount = 30, views = 900, commentsCount = 12, likes = 120, difficulty = Difficulty.FACIL),
        Post("p3", "u3", "rui", "Torre dos Clérigos", "Vale a pena subir ao fim da tarde.", Category.MONUMENTO, ContentType.FOTO,
            "https://picsum.photos/seed/clerigos/800/600", 41.1458, -8.6145, "Porto, Portugal", null, null, now - 3 * DAY,
            ratingAvg = 4.2, ratingCount = 9, views = 210, commentsCount = 3, likes = 22, difficulty = Difficulty.MEDIO),
        Post("p4", "u1", "andre", "Miradouro da Pedra Bela", "Vista sobre a albufeira da Caniçada.", Category.MONTANHA, ContentType.MIRADOURO,
            "https://picsum.photos/seed/pedrabela/800/600", 41.70, -8.16, "Terras de Bouro, Portugal", null, null, now - 5 * DAY,
            ratingAvg = 4.8, ratingCount = 20, views = 450, commentsCount = 4, likes = 70, difficulty = Difficulty.MEDIO),
        Post("p6", "u1", "andre", "Corrida na marginal", "10 km a abrir o dia.", Category.CIDADE, ContentType.CORRIDA,
            "https://picsum.photos/seed/marginal/800/600", 41.18, -8.69, "Matosinhos, Portugal", 10000.0, 2750, now - 4 * DAY,
            ratingAvg = 4.1, ratingCount = 7, views = 150, commentsCount = 2, likes = 25, difficulty = Difficulty.FACIL),
        Post("p5", "u2", "marta", "Passadiços do Paiva", "Ir cedo para evitar filas.", Category.NATUREZA, ContentType.CAMINHADA,
            "https://picsum.photos/seed/paiva/800/600", 40.98, -8.23, "Arouca, Portugal", 8700.0, 8100, now - 8 * DAY,
            ratingAvg = 4.4, ratingCount = 25, views = 600, commentsCount = 8, likes = 90, difficulty = Difficulty.FACIL),
    )

    val comments = mutableListOf(
        Comment("c1", "p1", "u2", "marta", "Que vista! Quanto tempo demoraste?", now - 20 * 60 * 60 * 1000L),
        Comment("c2", "p1", "u3", "rui", "Para a semana vou lá.", now - 10 * 60 * 60 * 1000L),
        Comment("c3", "p2", "u1", "andre", "Top!", now - DAY),
    )

    /** Avaliações: ratings[postId][userId] = estrelas */
    val ratings = mutableMapOf<String, MutableMap<String, Int>>()

    /** Gostos: likes[postId] = ids de quem deu gosto */
    val likes = mutableMapOf<String, MutableSet<String>>()

    /** Visualizações: views[postId] = ids de quem já viu (1 por utilizador) */
    val views = mutableMapOf<String, MutableSet<String>>()

    val lists = mutableListOf(
        FavoriteList("l1", "Para visitar no verão", listOf("p2")),
    )

    val messages = mutableListOf(
        Message("m1", "u2", "marta", "u1", "Viste a minha última publicação?", "p2", now - 3 * 60 * 60 * 1000L),
    )

    val notifications = mutableListOf(
        AppNotification("n1", "Nova publicação", "A marta publicou \"Praia da Ursa\"", "p2", 1_700_000_000_000L),
    )

    private var nextId = 100
    fun newId(prefix: String): String = "$prefix${nextId++}"
}
