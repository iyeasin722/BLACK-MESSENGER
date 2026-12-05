package com.example.navigation

import kotlinx.serialization.Serializable

@Serializable
data object SplashRoute

@Serializable
data object OnboardingRoute

@Serializable
data object HomeRoute

@Serializable
data object ChatsRoute

@Serializable
data object ContactsRoute

@Serializable
data object CallsRoute

@Serializable
data object ProfileRoute

@Serializable
data object SettingsRoute

@Serializable
data object PrivacySecurityRoute

@Serializable
data object StorageRoute

@Serializable
data object NotificationSettingsRoute

@Serializable
data class ChatDetailRoute(
    val chatId: String,
    val title: String
)

@Serializable
data object UploadManagerRoute

@Serializable
data object LoginRoute

@Serializable
data object TelegramAuthRoute

@Serializable
data object ArchitectureRoute
