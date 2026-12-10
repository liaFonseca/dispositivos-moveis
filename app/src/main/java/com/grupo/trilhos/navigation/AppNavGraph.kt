package com.grupo.trilhos.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.grupo.trilhos.ui.components.LoginRequired
import com.grupo.trilhos.ui.screens.auth.LoginScreen
import com.grupo.trilhos.ui.screens.auth.RegisterScreen
import com.grupo.trilhos.ui.screens.explore.ExploreScreen
import com.grupo.trilhos.ui.screens.feed.FeedScreen
import com.grupo.trilhos.ui.screens.post.PostDetailScreen
import com.grupo.trilhos.ui.screens.post.PublishScreen
import com.grupo.trilhos.ui.screens.profile.ProfileScreen
import com.grupo.trilhos.ui.screens.social.DashboardScreen
import com.grupo.trilhos.ui.screens.social.ListsScreen
import com.grupo.trilhos.ui.screens.social.MessagesScreen
import com.grupo.trilhos.viewmodel.AppViewModelProvider
import com.grupo.trilhos.viewmodel.NotificationsViewModel
import com.grupo.trilhos.viewmodel.SessionViewModel
import kotlinx.coroutines.delay

private data class BottomItem(val route: String, val pattern: String, val label: String, val icon: ImageVector)

private val bottomItems = listOf(
    BottomItem(Routes.FEED, Routes.FEED, "Feed", Icons.Filled.Home),
    BottomItem(Routes.EXPLORE, Routes.EXPLORE, "Explorar", Icons.Filled.Search),
    BottomItem(Routes.PUBLISH, Routes.PUBLISH, "Publicar", Icons.Filled.AddCircle),
    BottomItem(Routes.MY_PROFILE, Routes.MY_PROFILE, "Perfil", Icons.Filled.Person),
)

/**
 * Raiz da UI: barra inferior + NavHost com todos os ecrãs (Lab 4).
 * [openPostId]: publicação a abrir porque se tocou numa notificação (vem do MainActivity).
 */
@Composable
fun TrilhosApp(
    navController: NavHostController = rememberNavController(),
    openPostId: String? = null,
    onPostOpened: () -> Unit = {},
    notificationDestination: String? = null,
    onNotificationDestinationHandled: () -> Unit = {},
) {
    val sessionViewModel: SessionViewModel = viewModel(factory = AppViewModelProvider.Factory)
    val session by sessionViewModel.session.collectAsStateWithLifecycle()

    val notificationsViewModel: NotificationsViewModel = viewModel(factory = AppViewModelProvider.Factory)

    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(lifecycleOwner, notificationsViewModel, session?.userId) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                notificationsViewModel.pollNotifications()
                delay(15_000L)
            }
        }
    }

    LaunchedEffect(notificationDestination, openPostId) {
        when (notificationDestination) {

            "messages" -> {
                navController.navigate(Routes.MESSAGES) {
                    launchSingleTop = true
                }
                onNotificationDestinationHandled()
            }

            "post" -> {
    // Tocou-se numa notificação: abre o detalhe por cima do ecrã atual (o "voltar" regressa onde estava)
                if (openPostId != null) {
                    navController.navigate(Routes.postDetail(openPostId))
                    onPostOpened()
                    onNotificationDestinationHandled()
                }
            }

            "home" -> {
                val returnedToFeed = navController.popBackStack(
                    Routes.FEED,
                    inclusive = false
                )

                if (!returnedToFeed) {
                    navController.navigate(Routes.FEED)
                }

                onNotificationDestinationHandled()
            }

            // Compatibilidade com a abertura de publicações
            // através do mecanismo antigo.
            null -> {
                if (openPostId != null) {
                    navController.navigate(Routes.postDetail(openPostId))
                    onPostOpened()
                }
            }
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentPattern = backStackEntry?.destination?.route
    val socialRoutes = setOf(Routes.DASHBOARD, Routes.LISTS, Routes.MESSAGES)
    val showBottomBar = bottomItems.any { it.pattern == currentPattern } || currentPattern in socialRoutes

    // Nos ecrãs sociais, mantém o separador Perfil selecionado.
    val selectedBottomRoute =
        if (currentPattern in socialRoutes) Routes.MY_PROFILE
        else currentPattern

    Scaffold(
        contentWindowInsets = WindowInsets(0),   // cada ecrã trata das suas margens (TopAppBar)
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomItems.forEach { item ->
                        NavigationBarItem(
                            selected = selectedBottomRoute == item.pattern,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.FEED,
            modifier = Modifier.padding(padding),
        ) {
            val goToLogin = { navController.navigate(Routes.LOGIN) }
            val openPost = { postId: String -> navController.navigate(Routes.postDetail(postId)) }

            // ---------- Barra inferior ----------
            composable(Routes.FEED) {
                FeedScreen(session = session, onPostClick = openPost)
            }
            composable(Routes.EXPLORE) {
                ExploreScreen(onPostClick = openPost, onUserClick = { navController.navigate(Routes.profile(it)) })
            }
            composable(Routes.PUBLISH) {
                if (session == null) {
                    LoginRequired(onLoginClick = goToLogin, message = "Entra para publicares os teus sítios")
                } else {
                    PublishScreen(onPublished = {
                        navController.navigate(Routes.FEED) { popUpTo(Routes.FEED) { inclusive = true } }
                    })
                }
            }
            composable(Routes.MY_PROFILE) {
                ProfileScreen(
                    session = session,
                    onPostClick = openPost,
                    onLoginClick = goToLogin,
                    onBack = {},
                    onDashboardClick = { navController.navigate(Routes.DASHBOARD) },
                    onListsClick = { navController.navigate(Routes.LISTS) },
                    onMessagesClick = { navController.navigate(Routes.MESSAGES) },
                    onLogout = sessionViewModel::logout,
                )
            }
            composable(
                Routes.PROFILE,
                arguments = listOf(navArgument("userId") { type = NavType.StringType }),
            ) {
                ProfileScreen(
                    session = session,
                    onPostClick = openPost,
                    onLoginClick = goToLogin,
                    onBack = {navController.popBackStack()},
                    onDashboardClick = { navController.navigate(Routes.DASHBOARD) },
                    onListsClick = { navController.navigate(Routes.LISTS) },
                    onMessagesClick = { navController.navigate(Routes.MESSAGES) },
                    onLogout = sessionViewModel::logout,
                )
            }

            // ---------- Detalhe ----------
            composable(
                Routes.POST_DETAIL,
                arguments = listOf(navArgument("postId") { type = NavType.StringType }),
            ) {
                PostDetailScreen(
                    isLoggedIn = session != null,
                    onBack = { navController.popBackStack() },
                    onAuthorClick = { navController.navigate(Routes.profile(it)) },
                    onLoginClick = goToLogin,
                )
            }

            // ---------- Autenticação (Pessoa A) ----------
            composable(Routes.LOGIN) {
                LoginScreen(
                    onLoggedIn = { navController.popBackStack() },
                    onRegisterClick = { navController.navigate(Routes.REGISTER) },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Routes.REGISTER) {
                RegisterScreen(
                    onRegistered = { navController.popBackStack(Routes.LOGIN, inclusive = true) },
                    onBack = { navController.popBackStack() },
                )
            }

            // ---------- Social (Pessoa C) ----------
            composable(Routes.DASHBOARD) { DashboardScreen(onBack = { navController.popBackStack() }) }
            composable(Routes.LISTS) { ListsScreen(onBack = { navController.popBackStack() },
                                                    onPostClick = openPost) }
            composable(Routes.MESSAGES) {
                MessagesScreen(onBack = { navController.popBackStack() },
                               onPostClick = openPost,
                               onUserClick = {userId -> navController.navigate(Routes.profile(userId))})
            }
        }
    }
}
