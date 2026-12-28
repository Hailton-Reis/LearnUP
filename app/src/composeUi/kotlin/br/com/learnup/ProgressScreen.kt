package br.com.learnup

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun ProgressScreen(
    snapshot: ProgressSnapshot?,
    unavailable: Boolean,
    onBack: () -> Unit,
    onOpenModule: (String) -> Unit,
    onExplore: () -> Unit,
    onSettings: () -> Unit,
) {
    var reviewingOnly by rememberSaveable { mutableStateOf(true) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var errorsOnly by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val attempt = snapshot?.history?.firstOrNull { it.id == selectedId }
    val returnToList: () -> Unit = { selectedId = null }

    BackHandler(enabled = attempt != null, onBack = returnToList)

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column {
            LearnUpHeader(onBack = if (attempt == null) onBack else returnToList)
            when {
                unavailable -> ProgressNotice("Progresso indisponível", "Confira a recuperação dos dados locais em Ajustes.",
                    "Abrir Ajustes", onSettings)
                snapshot == null -> ProgressNotice("Seu progresso", "Carregando tentativas…")
                snapshot.history.isEmpty() -> ProgressNotice("Seu progresso",
                    "Conclua um exercício para ver seus acertos e o que vale revisar.", "Explorar trilhas", onExplore)
                attempt != null -> AttemptDetails(
                    attempt = attempt,
                    errorsOnly = errorsOnly,
                    onFilter = { errorsOnly = it },
                    onOpenModule = if (snapshot.hasModule(attempt.moduleId)) {
                        { onOpenModule(attempt.moduleId) }
                    } else null,
                )
                else -> {
                    val results = if (reviewingOnly) snapshot.pending else snapshot.history
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item { ScreenHeading("Seu progresso") }
                        item { ProgressSummary(snapshot) }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = reviewingOnly, onClick = { reviewingOnly = true },
                                    label = { Text("Para revisar") },
                                )
                                FilterChip(
                                    selected = !reviewingOnly, onClick = { reviewingOnly = false },
                                    label = { Text("Histórico") },
                                )
                            }
                            Text(
                                if (reviewingOnly) "Módulos com erros na última tentativa." else "Todas as tentativas registradas.",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        if (results.isEmpty()) {
                            item {
                                ProgressCard {
                                    Text("A última tentativa de cada módulo praticado está sem erros.")
                                }
                            }
                        }
                        items(results) { current ->
                            AttemptCard(current, reviewingOnly) {
                                errorsOnly = reviewingOnly
                                selectedId = current.id
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressSummary(snapshot: ProgressSnapshot) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "${snapshot.latest.size} de ${snapshot.modules.size} módulos praticados",
                style = MaterialTheme.typography.headlineSmall,
            )
            LinearProgressIndicator(
                progress = { snapshot.latest.size.toFloat() / snapshot.modules.size.coerceAtLeast(1) },
                modifier = Modifier.fillMaxWidth(),
                color = ColorProgressBar,
                trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = .24f),
            )
            val count = snapshot.history.size
            Text(if (count == 1) "1 tentativa registrada" else "$count tentativas registradas")
        }
    }
}

private val ColorProgressBar = androidx.compose.ui.graphics.Color(0xFF95F0C0)

@Composable
private fun AttemptCard(attempt: AttemptResult, needsReview: Boolean, onOpen: () -> Unit) {
    val date = remember(attempt.timestamp) {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, Locale("pt", "BR"))
            .format(Date(attempt.timestamp))
    }
    ProgressCard {
        Text(attempt.title, fontWeight = FontWeight.SemiBold)
        Text("${attempt.score} de ${attempt.total} acertos", style = MaterialTheme.typography.bodyMedium)
        Text(date, style = MaterialTheme.typography.bodyMedium)
        OutlinedButton(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            onClick = onOpen,
        ) {
            Text(if (needsReview) "Revisar erros" else "Ver respostas")
        }
    }
}

@Composable
private fun AttemptDetails(
    attempt: AttemptResult,
    errorsOnly: Boolean,
    onFilter: (Boolean) -> Unit,
    onOpenModule: (() -> Unit)?,
) {
    val shown = if (errorsOnly) attempt.answers.filterNot { it.correct() } else attempt.answers
    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenHeading(attempt.title)
            Text("${attempt.score} de ${attempt.total} acertos")
        }
        if (attempt.answers.isNotEmpty()) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !errorsOnly, onClick = { onFilter(false) }, label = { Text("Todas") })
                    FilterChip(selected = errorsOnly, onClick = { onFilter(true) }, label = { Text("Só erros") })
                }
            }
        }
        if (shown.isEmpty()) {
            item {
                ProgressCard {
                    Text(if (attempt.answers.isEmpty()) {
                        "O resultado está salvo. Os detalhes desta tentativa estão indisponíveis."
                    } else {
                        "Nenhum erro nesta tentativa."
                    })
                }
            }
        }
        items(shown) { answer ->
            val fill = if (answer.correct()) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.errorContainer
            val foreground = if (answer.correct()) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onErrorContainer
            ProgressCard(fill, foreground) {
                Text(answer.question(), fontWeight = FontWeight.SemiBold)
                Text("Sua resposta: ${answer.selected()}")
                if (!answer.correct()) {
                    Text("Resposta correta: ${answer.expected()}", fontWeight = FontWeight.SemiBold)
                }
                Text(answer.explanation(), style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (onOpenModule != null) {
            item {
                Button(onClick = onOpenModule, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Revisitar módulo")
                }
            }
        }
    }
}

@Composable
private fun ProgressCard(
    fill: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surface,
    foreground: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = fill, contentColor = foreground),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(17.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) { content() }
    }
}

@Composable
private fun ScreenHeading(title: String) {
    Text(title, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
}

@Composable
private fun ProgressNotice(title: String, message: String, label: String? = null, action: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenHeading(title)
        Text(message)
        if (label != null && action != null) Button(onClick = action) { Text(label) }
    }
}
