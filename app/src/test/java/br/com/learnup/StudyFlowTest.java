package br.com.learnup;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.zip.ZipFile;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class StudyFlowTest {
    private Context context;

    @Before public void resetStore() {
        context = RuntimeEnvironment.getApplication();
        new File(context.getFilesDir(), "study.json").delete();
        new File(context.getFilesDir(), "study.previous.json").delete();
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().clear().commit();
    }

    @Test public void studiesAndPersistsAnAttempt() throws Exception {
        var controller = Robolectric.buildActivity(MainActivity.class).setup();
        View view = controller.get().getWindow().getDecorView();
        tap(view, "Começar a estudar");
        tap(view, "Próximo trecho");
        tap(view, "Ir para o exercício");
        tap(view, "=B3*$F$1");
        assertNotNull(find(view, "Resposta correta"));
        tap(view, "Próxima questão");
        tap(view, "Procurar pedidos duplicados na chave da junção");
        tap(view, "Concluir exercício");
        assertNotNull(find(view, "2 de 2 acertos"));
        controller.pause().stop().destroy();

        StudyStore reopened = new StudyStore(context);
        assertEquals(1, reopened.position("excel"));
        assertEquals(1, reopened.attempts().size());
        assertEquals(2, reopened.attempts().get(0).getInt("score"));
    }

    @Test public void resumesApiSimulationFromItsNextCursorWithoutDuplicatingThePage() {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("lastLesson", "api").commit();
        var controller = Robolectric.buildActivity(MainActivity.class).setup();
        View view = controller.get().getWindow().getDecorView();
        tap(view, "Continuar em API para Power BI");
        tap(view, "Abrir simulação");
        tap(view, "Consultar a primeira página");
        assertNotNull(find(view, "Página 1 recebida. Cursor da próxima página: p2."));
        tap(view, "Seguir o cursor p2");
        tap(view, "Seguir o cursor p2");
        assertNotNull(find(view, "PED-101   PED-102   PED-103   PED-104"));
        controller.pause().stop().destroy();
    }

    @Test public void opensTheComposePracticeForTheCurrentLesson() {
        var controller = Robolectric.buildActivity(MainActivity.class).setup();
        View view = controller.get().getWindow().getDecorView();
        tap(view, "Começar a estudar");
        tap(view, "Praticar no Excel");
        var launched = org.robolectric.Shadows.shadowOf(controller.get()).getNextStartedActivity();
        var expected = PracticeActivity.intentFor(context, "excel");
        assertNotNull(launched);
        assertEquals(expected.getComponent(), launched.getComponent());
        assertEquals(expected.getExtras().getString("br.com.learnup.practice.LESSON"),
            launched.getExtras().getString("br.com.learnup.practice.LESSON"));
    }

    @Test public void bundledWorkbookCanBeExportedWithoutNetworkOrFilePermissions() throws Exception {
        var output = new java.io.ByteArrayOutputStream();
        PracticeKit.copyWorkbook(context, output);
        var parts = new java.util.HashSet<String>();
        try (var zip = new java.util.zip.ZipInputStream(
                new java.io.ByteArrayInputStream(output.toByteArray()))) {
            java.util.zip.ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) parts.add(entry.getName());
        }
        assertTrue(parts.contains("xl/workbook.xml"));
        assertTrue(parts.contains("xl/worksheets/sheet1.xml"));
        assertTrue(parts.contains("xl/worksheets/sheet2.xml"));
        assertTrue(parts.contains("xl/worksheets/sheet3.xml"));
        assertTrue(parts.contains("xl/tables/table1.xml"));
    }

    @Test public void sapLabFindsAndReconcilesTheRepeatedOrder() {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .edit().putString("lastLesson", "sap").commit();
        var controller = Robolectric.buildActivity(MainActivity.class).setup();
        View view = controller.get().getWindow().getDecorView();
        tap(view, "Continuar em SAP com Excel");
        tap(view, "Abrir simulação");
        tap(view, "Importar Exportação A");
        tap(view, "Importar Exportação B");
        assertNotNull(find(view, "4 pedidos · R$ 430,00"));
        assertNotNull(find(view, "Divergência de R$ 85,00. O pedido 000124 aparece nos dois lotes."));
        tap(view, "Remover repetição pela chave");
        assertNotNull(find(view, "3 pedidos · R$ 345,00"));
        assertNotNull(find(view, "Conferência concluída. Os pedidos e o total correspondem ao relatório."));
        controller.pause().stop().destroy();
    }

    @Test public void opensComposeProgressAndPreservesLegacyAnswers() throws Exception {
        StudyStore first = new StudyStore(context);
        first.record(first.find("excel"), 1, new JSONArray().put(1).put(1));
        JSONObject legacy = first.snapshot();
        legacy.getJSONArray("attempts").getJSONObject(0).remove("questions");
        try (var output = new FileOutputStream(new File(context.getFilesDir(), "study.json"))) {
            output.write(legacy.toString().getBytes(StandardCharsets.UTF_8));
        }
        var controller = Robolectric.buildActivity(MainActivity.class).setup();
        View view = controller.get().getWindow().getDecorView();
        tap(view, "Progresso");
        var launched = org.robolectric.Shadows.shadowOf(controller.get()).getNextStartedActivityForResult();
        assertNotNull(launched);
        assertEquals(ProgressActivity.intentFor(context).getComponent(), launched.intent.getComponent());

        var restored = new StudyStore(context);
        var answers = StudyReview.answers(restored.attempts().get(0), restored.find("excel"));
        assertEquals("=B3*$F$2", answers.get(0).selected());
        assertEquals("=B3*$F$1", answers.get(0).expected());
        assertFalse(answers.get(0).correct());

        var result = new android.content.Intent().putExtra("br.com.learnup.progress.DESTINATION", "lesson/excel");
        controller.get().onActivityResult(launched.requestCode, android.app.Activity.RESULT_OK, result);
        assertNotNull(find(view, "Fórmulas do Excel"));
        controller.pause().stop().destroy();
    }

    @Test public void newAttemptKeepsItsQuestionEvenIfTheLessonChanges() throws Exception {
        StudyStore local = new StudyStore(context);
        JSONObject original = local.find("excel");
        local.record(original, 1, new JSONArray().put(1).put(1));
        JSONObject edited = new JSONObject(original.toString());
        edited.getJSONArray("questions").getJSONObject(0).put("prompt", "Outro enunciado");
        var review = StudyReview.answers(new StudyStore(context).attempts().get(0), edited);
        assertEquals(2, review.size());
        assertEquals(original.getJSONArray("questions").getJSONObject(0).getString("prompt"),
            review.get(0).question());
    }

    @Test public void mergingRepeatedSnapshotsDoesNotDuplicateAttempts() throws Exception {
        StudyStore local = new StudyStore(context);
        for (JSONObject lesson : local.lessons()) StudyStore.validateLesson(lesson);
        local.record(local.find("excel"), 1, new JSONArray().put(0).put(2));
        JSONObject copied = local.snapshot();
        local.merge(Collections.singletonList(copied));
        local.merge(Collections.singletonList(copied));
        assertEquals(1, new StudyStore(context).attempts().size());
    }

    @Test public void restoresAValidatedPreviousCopyAndKeepsTheDamagedFile() throws Exception {
        StudyStore store = new StudyStore(context);
        store.record(store.find("excel"), 1, new JSONArray().put(0).put(2));
        store.savePosition("excel", 1);
        File original = new File(context.getFilesDir(), "study.json");
        try (var output = new FileOutputStream(original)) {
            output.write("{bad data".getBytes(StandardCharsets.UTF_8));
        }
        StudyStore damaged = new StudyStore(context);
        assertTrue(damaged.hasPrevious());
        damaged.restorePrevious();
        assertFalse(damaged.recovery);
        assertEquals(1, new StudyStore(context).attempts().size());
        assertEquals(9, new File(context.getFilesDir(), "study.recovery-original.json").length());
    }

    @Test public void failedRecoveryPreservesOriginalAndCanExportDiagnostics() throws Exception {
        File original = new File(context.getFilesDir(), "study.json");
        try (var output = new FileOutputStream(original)) {
            output.write("{bad data".getBytes(StandardCharsets.UTF_8));
        }
        StudyStore damaged = new StudyStore(context);
        assertTrue(damaged.recovery);
        assertThrows(java.io.IOException.class, () -> damaged.savePosition("excel", 1));
        assertEquals(9, original.length());

        Diagnostics diagnostics = new Diagnostics(context);
        diagnostics.event("test", "recovery");
        diagnostics.event("test", "Bearer data is not a safe event value");
        try (ZipFile zip = new ZipFile(diagnostics.export(true, 5, 0))) {
            assertNotNull(zip.getEntry("manifesto.json"));
            try (var stream = zip.getInputStream(zip.getEntry("eventos.json"))) {
                String events = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
                assertTrue(events.contains("recovery"));
                assertFalse(events.contains("Bearer"));
            }
        }
    }

    private static void tap(View root, String label) {
        View item = find(root, label);
        assertNotNull(label, item);
        assertTrue(label, item.performClick());
    }

    private static View find(View root, String label) {
        if (root instanceof TextView view && label.contentEquals(view.getText())) return root;
        if (root instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                View match = find(group.getChildAt(i), label);
                if (match != null) return match;
            }
        }
        return null;
    }
}
