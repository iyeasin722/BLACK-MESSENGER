package com.example.firebase

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseCloudRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    private val safeIdRegex = Regex("^[a-zA-Z0-9_-]{1,128}$")
    private val allowedCategories = setOf("Note", "Link", "Contact", "Channel")

    private fun bookmarksCollection(uid: String) =
        firestore.collection("users").document(uid).collection("bookmarks")

    private fun miniAppsCollection(uid: String) =
        firestore.collection("users").document(uid).collection("mini_apps")

    fun observeBookmarks(uid: String): Flow<List<CloudBookmark>> = callbackFlow {
        val path = "users/$uid/bookmarks"
        val listener = bookmarksCollection(uid)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    try {
                        handleFirestoreError(error, OperationType.LIST, path)
                    } catch (e: Exception) {
                        close(e)
                    }
                    return@addSnapshotListener
                }
                val items = snapshot?.documents.orEmpty().mapNotNull { doc ->
                    doc.toObject(
                        CloudBookmark::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.pinned }
                trySend(items)
            }
        awaitClose { listener.remove() }
    }

    fun observePinnedMiniApps(uid: String): Flow<List<PinnedMiniApp>> = callbackFlow {
        val path = "users/$uid/mini_apps"
        val listener = miniAppsCollection(uid)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    try {
                        handleFirestoreError(error, OperationType.LIST, path)
                    } catch (e: Exception) {
                        close(e)
                    }
                    return@addSnapshotListener
                }
                val items = snapshot?.documents.orEmpty().mapNotNull { doc ->
                    doc.toObject(
                        PinnedMiniApp::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                trySend(items)
            }
        awaitClose { listener.remove() }
    }

    suspend fun createBookmark(
        uid: String,
        title: String,
        note: String?,
        link: String?,
        category: String,
        pinned: Boolean = false
    ): String {
        val cleanTitle = title.trim().take(120)
        require(cleanTitle.isNotEmpty()) { "Title cannot be empty" }
        val cleanCategory = category.takeIf { it in allowedCategories } ?: "Note"
        val docId = "bm_${UUID.randomUUID().toString().replace("-", "").take(24)}"
        val path = "users/$uid/bookmarks/$docId"
        val payload = mapOf<String, Any?>(
            "ownerUid" to uid,
            "title" to cleanTitle,
            "note" to note?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
            "link" to link?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
            "category" to cleanCategory,
            "pinned" to pinned,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        return try {
            bookmarksCollection(uid).document(docId).set(payload).await()
            docId
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.CREATE, path)
        }
    }

    suspend fun toggleBookmarkPinned(uid: String, bookmarkId: String, nextPinned: Boolean) {
        require(safeIdRegex.matches(bookmarkId)) { "Invalid bookmark id" }
        val path = "users/$uid/bookmarks/$bookmarkId"
        val updates = mapOf<String, Any>(
            "pinned" to nextPinned,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            bookmarksCollection(uid).document(bookmarkId).update(updates).await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.UPDATE, path)
        }
    }

    suspend fun deleteBookmark(uid: String, bookmarkId: String) {
        require(safeIdRegex.matches(bookmarkId)) { "Invalid bookmark id" }
        val path = "users/$uid/bookmarks/$bookmarkId"
        try {
            bookmarksCollection(uid).document(bookmarkId).delete().await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, path)
        }
    }

    suspend fun pinMiniApp(
        uid: String,
        botUsername: String,
        title: String,
        startParam: String? = null
    ): String {
        val cleanBot = botUsername.trim().removePrefix("@").take(64)
        require(cleanBot.isNotEmpty()) { "Bot username is required" }
        val cleanTitle = title.trim().ifEmpty { "@$cleanBot" }.take(80)
        val cleanStart = startParam?.trim()?.takeIf { it.isNotEmpty() }?.take(256)
        val launchUrl = buildString {
            append("https://t.me/")
            append(cleanBot)
            if (cleanStart != null) {
                append("?startapp=")
                append(cleanStart)
            }
        }.take(300)

        val rawId = cleanBot.lowercase().replace(Regex("[^a-z0-9_-]"), "_")
        val docId = "app_${rawId}_${UUID.randomUUID().toString().take(8)}".take(128)
        val path = "users/$uid/mini_apps/$docId"
        val payload = mapOf<String, Any?>(
            "ownerUid" to uid,
            "botUsername" to cleanBot,
            "title" to cleanTitle,
            "startParam" to cleanStart,
            "launchUrl" to launchUrl,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        return try {
            miniAppsCollection(uid).document(docId).set(payload).await()
            docId
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.CREATE, path)
        }
    }

    suspend fun deletePinnedMiniApp(uid: String, appId: String) {
        require(safeIdRegex.matches(appId)) { "Invalid app id" }
        val path = "users/$uid/mini_apps/$appId"
        try {
            miniAppsCollection(uid).document(appId).delete().await()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, path)
        }
    }
}
