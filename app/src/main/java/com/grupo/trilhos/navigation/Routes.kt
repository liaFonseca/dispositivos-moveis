package com.grupo.trilhos.navigation

/** Todas as rotas da app num só sítio. Passamos só ids nas rotas, nunca objetos inteiros (Lab 4). */
object Routes {
    // Barra inferior
    const val FEED = "feed"
    const val EXPLORE = "explore"
    const val PUBLISH = "publish"
    const val PROFILE = "profile/{userId}"
    const val MY_PROFILE = "profile/me"

    // Outros ecrãs
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val POST_DETAIL = "post/{postId}"
    const val DASHBOARD = "dashboard"
    const val LISTS = "lists"
    const val MESSAGES = "messages"

    fun postDetail(postId: String) = "post/$postId"
    fun profile(userId: String) = "profile/$userId"
}
