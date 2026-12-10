package com.grupo.trilhos.viewmodel

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.grupo.trilhos.di.ServiceLocator

/**
 * Fábrica única para todos os ViewModels (faz o mesmo que o TaskListViewModelFactory do Lab 4,
 * mas para todos de uma vez). Uso num ecrã:
 *     val viewModel: FeedViewModel = viewModel(factory = AppViewModelProvider.Factory)
 * Quando criarem um ViewModel novo, acrescentem um initializer aqui.
 */
object AppViewModelProvider {
    val Factory: ViewModelProvider.Factory = viewModelFactory {
        initializer { SessionViewModel(ServiceLocator.authRepository) }
        initializer { AuthViewModel(ServiceLocator.authRepository) }
        initializer {
            FeedViewModel(
                ServiceLocator.postRepository,
                ServiceLocator.connectivityObserver.observe(),
                ServiceLocator.pendingPostQueue.pendingCount,
            )
        }
        initializer { ExploreViewModel(ServiceLocator.postRepository, ServiceLocator.userRepository) }
        initializer {
            PostDetailViewModel(
                createSavedStateHandle(),
                ServiceLocator.postRepository,
                ServiceLocator.interactionRepository,
                ServiceLocator.listRepository,
                ServiceLocator.socialRepository,
                ServiceLocator.userRepository,
            )
        }
        initializer {
            PublishViewModel(
                ServiceLocator.postRepository,
                ServiceLocator.pendingPostQueue,
                ServiceLocator.connectivityObserver.observe(),
            )
        }
        initializer {
            ProfileViewModel(
                createSavedStateHandle(),
                ServiceLocator.sessionManager,
                ServiceLocator.userRepository,
                ServiceLocator.postRepository,
            )
        }
        initializer { DashboardViewModel(ServiceLocator.sessionManager, ServiceLocator.postRepository) }
        initializer { ListsViewModel(ServiceLocator.listRepository, ServiceLocator.postRepository) }
        initializer { MessagesViewModel(ServiceLocator.socialRepository, ServiceLocator.sessionManager,
            ServiceLocator.userRepository) }

        initializer {
            NotificationsViewModel(ServiceLocator.getApplication())
        }
    }
}
