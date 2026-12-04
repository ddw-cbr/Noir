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

    /** A readable reason for a failed sign-in, from Google's status code */
    fun describe(context: Context, error: Throwable?): String {
        val code = (error as? com.google.android.gms.common.api.ApiException)?.statusCode
        val unregistered = error?.message?.contains("UNREGISTERED_ON_API_CONSOLE") == true
        val reason = when {
            unregistered -> context.getString(app.olauncher.R.string.google_error_developer)
            else -> when (code) {
            10 -> context.getString(app.olauncher.R.string.google_error_developer)
            12501, 16 -> context.getString(app.olauncher.R.string.google_error_cancelled)
            7 -> context.getString(app.olauncher.R.string.tasks_offline)
            null -> error?.message ?: context.getString(app.olauncher.R.string.google_error_unknown)
            else -> error.message ?: ""
            }
        }
        return if (code != null) "$reason\n\n(Google: $code)" else reason
    }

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
            .addOnFailureListener { onResult(false, describe(activity, it)) }
    }

    /** Reads the answer of the consent page: null when signed in, otherwise why not */
    fun handleResult(activity: Activity, data: Intent?): String? = try {
        val result: AuthorizationResult = Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(data)
        if (result.accessToken != null) null else activity.getString(app.olauncher.R.string.google_error_unknown)
    } catch (e: Exception) {
        describe(activity, e)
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
