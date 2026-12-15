package com.example.firebase

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed interface GoogleAuthAttemptResult {
    data class Success(val user: FirebaseUser) : GoogleAuthAttemptResult
    data object Cancelled : GoogleAuthAttemptResult
    data class Failure(val message: String) : GoogleAuthAttemptResult
}

object FirebaseCredentialAuth {
    private const val TAG = "FirebaseCredentialAuth"

    @SuppressLint("DiscouragedApi")
    suspend fun signInWithGoogle(activityContext: Context): GoogleAuthAttemptResult {
        val webClientIdResId = activityContext.resources.getIdentifier(
            "default_web_client_id",
            "string",
            activityContext.packageName
        )
        val webClientId = if (webClientIdResId != 0) {
            activityContext.getString(webClientIdResId).trim()
        } else {
            ""
        }
        if (webClientId.isBlank()) {
            return GoogleAuthAttemptResult.Failure("Google OAuth web client ID is missing in build config.")
        }

        val credentialManager = CredentialManager.create(activityContext)
        val googleOption = GetSignInWithGoogleOption.Builder(webClientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleOption)
            .build()

        return try {
            val result = credentialManager.getCredential(
                context = activityContext,
                request = request
            )
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                val authResult = Firebase.auth.signInWithCredential(firebaseCred).await()
                val user = authResult.user
                    ?: return GoogleAuthAttemptResult.Failure("Firebase sign-in returned no user.")
                GoogleAuthAttemptResult.Success(user)
            } else {
                GoogleAuthAttemptResult.Failure("Unsupported credential type returned.")
            }
        } catch (_: GetCredentialCancellationException) {
            GoogleAuthAttemptResult.Cancelled
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credential available on device", e)
            GoogleAuthAttemptResult.Failure(
                "No Google account is signed in on this device. Add a Google account in device settings and try again."
            )
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Credential Manager sign-in failed", e)
            GoogleAuthAttemptResult.Failure(
                e.localizedMessage ?: "Unable to verify Google account on this device."
            )
        } catch (e: Exception) {
            Log.e(TAG, "Firebase Google sign-in failed", e)
            GoogleAuthAttemptResult.Failure(
                e.localizedMessage ?: "Google Sign-In failed."
            )
        }
    }

    suspend fun signOut(context: Context) = withContext(NonCancellable) {
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }.onFailure { e ->
            Log.w(TAG, "clearCredentialState failed during sign-out", e)
        }
        Firebase.auth.signOut()
    }
}
