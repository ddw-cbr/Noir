package app.olauncher.tasks

import android.app.Activity
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import java.util.concurrent.TimeUnit

/**
 * Access to Google Tasks through Google Play services. Google matches the app by its package
 * name and signing certificate against the Android client in the user's Cloud project.
 */
object GoogleAuth {

    private fun request() = AuthorizationRequest.builder()
        .setRequestedScopes(listOf(Scope(GoogleTasks.SCOPE)))
        .build()

    /** Starts sign-in; Google may show an account picker and a consent page */
    fun signIn(activity: Activity, requestCode: Int, onResult: (Boolean, String?) -> Unit) {
        Identity.getAuthorizationClient(activity).authorize(request())
            .addOnSuccessListener { result ->
                if (result.hasResolution()) {
                    try {
                        @Suppress("DEPRECATION")
                        activity.startIntentSenderForResult(result.pendingIntent!!.intentSender, requestCode, null, 0, 0, 0)
                    } catch (e: Exception) {
                        onResult(false, e.message)
                    }
                } else onResult(result.accessToken != null, null)
            }
            .addOnFailureListener { onResult(false, it.message) }
    }

    /** Reads the answer of the consent page */
    fun handleResult(activity: Activity, data: Intent?): Boolean = try {
        val result: AuthorizationResult = Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(data)
        result.accessToken != null
    } catch (e: Exception) {
        false
    }

    /** A fresh access token without any UI (blocking, call off the main thread) */
    fun token(context: Context): String {
        val result = try {
            Tasks.await(Identity.getAuthorizationClient(context).authorize(request()), 20, TimeUnit.SECONDS)
        } catch (e: Exception) {
            throw AuthRequiredException()
        }
        if (result.hasResolution()) throw AuthRequiredException()
        return result.accessToken ?: throw AuthRequiredException()
    }
}
