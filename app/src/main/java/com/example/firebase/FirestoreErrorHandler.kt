package com.example.firebase

import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    GET,
    LIST,
    WRITE
}

@Keep
@Serializable
data class FirestoreErrorInfo(
    val error: String,
    val operationType: String,
    val path: String?,
    val userId: String?,
    val isAnonymous: Boolean?,
    val providerIds: List<String>
)

private val errorJson = Json { encodeDefaults = true }

fun handleFirestoreError(
    error: Exception,
    operationType: OperationType,
    path: String?
): Nothing {
    val user = Firebase.auth.currentUser
    val errInfo = FirestoreErrorInfo(
        error = error.message ?: error.toString(),
        operationType = operationType.name.lowercase(),
        path = path,
        userId = user?.uid,
        isAnonymous = user?.isAnonymous,
        providerIds = user?.providerData?.mapNotNull { it.providerId } ?: emptyList()
    )
    Log.e("FirestoreError", errorJson.encodeToString(errInfo))
    throw error
}
