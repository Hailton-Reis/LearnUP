package br.com.learnup;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.io.IOException;

public final class PracticeActivity extends ClassicScreen {
    private static final String LESSON = "br.com.learnup.practice.LESSON";
    private static final int CREATE_WORKBOOK = 617;
    private PracticeKit.Exercise exercise;
    private boolean answerVisible;

    public static Intent intentFor(Context context, String lessonId) {
        return new Intent(context, PracticeActivity.class).putExtra(LESSON, lessonId);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        String id = getIntent().getStringExtra(LESSON);
        exercise = id == null ? null : PracticeKit.forLesson(id);
        if (exercise == null) {
            finish();
            return;
        }
        answerVisible = state != null && state.getBoolean("answer");
        showExercise();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("answer", answerVisible);
    }

    private void showExercise() {
        LinearLayout content = page();
        heading(content, exercise.title(), 36);
        paragraph(content, "Salve a planilha e abra a aba " + exercise.tab() + " no Excel.", 16, false);
        action(content, "Salvar planilha (.xlsx)", this::chooseDestination, true);
        LinearLayout instructions = card(content, false);
        heading(instructions, "Seu desafio", 27);
        int i = 1;
        for (String step : exercise.steps()) {
            paragraph(instructions, i++ + ". " + step, 16, false).setPadding(0, dp(6), 0, 0);
        }
        action(content, answerVisible ? "Ocultar conferência" : "Ver resultado esperado", () -> {
            answerVisible = !answerVisible;
            showExercise();
        }, false);
        if (answerVisible) {
            LinearLayout answer = card(content, false);
            heading(answer, "Conferência", 25);
            paragraph(answer, exercise.answer(), 16, false);
        }
    }

    private void chooseDestination() {
        try {
            startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType(PracticeKit.MIME_TYPE)
                .putExtra(Intent.EXTRA_TITLE, PracticeKit.FILE_NAME), CREATE_WORKBOOK);
        } catch (ActivityNotFoundException error) {
            Toast.makeText(this, "O seletor de arquivos está indisponível.", Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent reply) {
        super.onActivityResult(request, result, reply);
        if (request != CREATE_WORKBOOK || result != RESULT_OK || reply == null || reply.getData() == null) return;
        Uri document = reply.getData();
        new Thread(() -> {
            try (var output = getContentResolver().openOutputStream(document, "wt")) {
                if (output == null) throw new IOException("No document stream");
                PracticeKit.copyWorkbook(this, output);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    new AlertDialog.Builder(this).setTitle("Planilha salva")
                        .setNegativeButton("Continuar", null)
                        .setPositiveButton("Abrir arquivo", (dialog, which) -> openDocument(document))
                        .show();
                });
            } catch (IOException | SecurityException error) {
                runOnUiThread(() -> Toast.makeText(this, "Não foi possível salvar a planilha.", Toast.LENGTH_LONG).show());
            }
        }, "learnup-workbook").start();
    }

    private void openDocument(Uri document) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(document, PracticeKit.MIME_TYPE)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        } catch (ActivityNotFoundException error) {
            Toast.makeText(this, "Abra a planilha em um aplicativo compatível com Excel.", Toast.LENGTH_LONG).show();
        }
    }
}
