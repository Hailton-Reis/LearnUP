package br.com.learnup

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class PracticeActivity : ComponentActivity() {
    private var saving by mutableStateOf(false)
    private var savedDocument by mutableStateOf<Uri?>(null)
    private var error by mutableStateOf<String?>(null)

    private val createDocument = registerForActivityResult(
        ActivityResultContracts.CreateDocument(PracticeKit.MIME_TYPE),
    ) { document ->
        if (document != null) saveWorkbook(document)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val lessonId = intent.getStringExtra(LESSON)
        val exercise = lessonId?.let(PracticeKit::forLesson)
        if (exercise == null) {
            finish()
            return
        }

        setContent {
            LearnUpTheme {
                PracticeScreen(
                    exercise = exercise,
                    saving = saving,
                    onSave = ::chooseLocation,
                    onBack = ::finish,
                )
                savedDocument?.let { document ->
                    AlertDialog(
                        onDismissRequest = { savedDocument = null },
                        title = { Text("Planilha salva") },
                        text = { Text("Abra o arquivo no Excel ou continue a atividade no LearnUp.") },
                        confirmButton = {
                            TextButton(onClick = {
                                savedDocument = null
                                openWorkbook(document)
                            }) { Text("Abrir arquivo") }
                        },
                        dismissButton = {
                            TextButton(onClick = { savedDocument = null }) { Text("Continuar") }
                        },
                    )
                }
                error?.let { message ->
                    AlertDialog(
                        onDismissRequest = { error = null },
                        title = { Text("Planilha do LearnUp") },
                        text = { Text(message) },
                        confirmButton = {
                            TextButton(onClick = { error = null }) { Text("Entendi") }
                        },
                    )
                }
            }
        }
    }

    private fun chooseLocation() {
        if (saving) return
        try {
            createDocument.launch(PracticeKit.FILE_NAME)
        } catch (_: ActivityNotFoundException) {
            error = "O seletor de arquivos do Android está indisponível."
        }
    }

    private fun saveWorkbook(document: Uri) {
        saving = true
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val output = contentResolver.openOutputStream(document, "wt")
                        ?: throw IOException("No document stream")
                    output.use { PracticeKit.copyWorkbook(this@PracticeActivity, it) }
                }
                savedDocument = document
            } catch (_: IOException) {
                error = "Não foi possível salvar a planilha. Tente outra pasta."
            } catch (_: SecurityException) {
                error = "O Android não permitiu gravar nessa pasta. Tente outro local."
            } finally {
                saving = false
            }
        }
    }

    private fun openWorkbook(document: Uri) {
        val open = Intent(Intent.ACTION_VIEW)
            .setDataAndType(document, PracticeKit.MIME_TYPE)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            startActivity(open)
        } catch (_: ActivityNotFoundException) {
            error = "A planilha está salva. Abra o arquivo em um aplicativo compatível com Excel."
        }
    }

    companion object {
        private const val LESSON = "br.com.learnup.practice.LESSON"

        @JvmStatic
        fun intentFor(context: Context, lessonId: String): Intent =
            Intent(context, PracticeActivity::class.java).putExtra(LESSON, lessonId)
    }
}
