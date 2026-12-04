package app.olauncher.tasks

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import app.olauncher.MainActivity
import app.olauncher.R
import kotlin.concurrent.thread

/** The browser comes back here after Microsoft sign-in (app.noir.launcher://auth?code=…) */
class AuthRedirectActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent?.data
        if (uri == null) {
            finish()
            return
        }
        val repository = TasksRepository(this)
        thread {
            val ok = try {
                repository.microsoft.finishSignIn(uri)
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
            runOnUiThread {
                Toast.makeText(this, if (ok) R.string.tasks_signed_in else R.string.tasks_sign_in_failed, Toast.LENGTH_SHORT).show()
                startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
                finish()
            }
        }
    }
}
