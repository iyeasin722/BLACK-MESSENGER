package com.example.navigation

import kotlinx.serialization.Serializable

@Serializable
data object SplashRoute

@Serializable
data object OnboardingRoute

@Serializable
data object HomeRoute

@Serializable
data object SpaceRoute

@Serializable
data object TelegramRoute

@Serializable
data object BlackRoute

@Serializable
data object ContactsRoute

@Serializable
data object CallsRoute

@Serializable
data object ProfileRoute

@Serializable
data object SettingsRoute

@Serializable
data class ChatDetailRoute(
    val modeName: String,
    val chatId: String,
    val title: String,
    val isPreview: Boolean = false
)

@Serializable
data object UploadManagerRoute

@Serializable
data object TelegramAuthRoute

@Serializable
data object BlackAuthRoute

@Serializable
data object ArchitectureRoute

@Serializable
data object ActiveCallRoute
