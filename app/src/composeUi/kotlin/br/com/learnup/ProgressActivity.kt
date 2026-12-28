package br.com.learnup

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException
import java.io.IOException

class ProgressActivity : ComponentActivity() {
    private var snapshot by mutableStateOf<ProgressSnapshot?>(null)
    private var unavailable by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LearnUpTheme {
                ProgressScreen(
                    snapshot = snapshot,
                    unavailable = unavailable,
                    onBack = ::finish,
                    onOpenModule = { id -> returnToMain("lesson/$id") },
                    onExplore = { returnToMain("library") },
                    onSettings = { returnToMain("tools") },
                )
            }
        }

        lifecycleScope.launch {
            try {
                snapshot = withContext(Dispatchers.IO) {
                    val store = StudyStore(this@ProgressActivity)
                    if (store.recovery) null else ProgressSnapshot.read(store)
                }
                unavailable = snapshot == null
            } catch (_: IOException) {
                unavailable = true
            } catch (_: JSONException) {
                unavailable = true
            }
        }
    }

    private fun returnToMain(destination: String) {
        setResult(RESULT_OK, Intent().putExtra(DESTINATION, destination))
        finish()
    }

    companion object {
        private const val DESTINATION = "br.com.learnup.progress.DESTINATION"

        @JvmStatic fun intentFor(context: Context) = Intent(context, ProgressActivity::class.java)

        @JvmStatic fun destinationFrom(result: Intent): String? = result.getStringExtra(DESTINATION)
    }
}
