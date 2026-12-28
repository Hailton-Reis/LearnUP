package br.com.learnup;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;

import org.json.JSONObject;

import java.text.DateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

public final class ProgressActivity extends ClassicScreen {
    private static final String DESTINATION = "br.com.learnup.progress.DESTINATION";
    private StudyStore store;
    private List<JSONObject> history;
    private boolean reviewing = true;
    private boolean errorsOnly;
    private JSONObject selected;

    public static Intent intentFor(Context context) {
        return new Intent(context, ProgressActivity.class);
    }

    public static String destinationFrom(Intent result) {
        return result.getStringExtra(DESTINATION);
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        try {
            store = new StudyStore(this);
            if (!store.recovery) history = store.attempts();
        } catch (java.io.IOException | org.json.JSONException error) {
            history = null;
        }
        if (saved != null && history != null) {
            reviewing = saved.getBoolean("reviewing", true);
            errorsOnly = saved.getBoolean("errors");
            String id = saved.getString("selected");
            for (JSONObject attempt : history) if (attempt.optString("id").equals(id)) selected = attempt;
        }
        render();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("reviewing", reviewing);
        state.putBoolean("errors", errorsOnly);
        if (selected != null) state.putString("selected", selected.optString("id"));
    }

    private void render() {
        if (selected != null) {
            review();
            return;
        }
        LinearLayout content = page();
        heading(content, "Seu progresso", 36);
        if (history == null) {
            paragraph(content, "Confira a recuperação dos dados locais em Ajustes.", 16, false);
            action(content, "Abrir Ajustes", () -> destination("tools"), true);
            return;
        }
        if (history.isEmpty()) {
            paragraph(content, "Conclua um exercício para ver seus acertos e o que vale revisar.", 16, false);
            action(content, "Explorar trilhas", () -> destination("library"), true);
            return;
        }
        var latest = new LinkedHashMap<String, JSONObject>();
        for (JSONObject item : history) {
            String lesson = item.optString("lesson");
            if (store.find(lesson) != null) latest.putIfAbsent(lesson, item);
        }
        LinearLayout summary = card(content, false);
        heading(summary, latest.size() + " de " + store.lessons().size() + " módulos praticados", 28);
        paragraph(summary, history.size() + " tentativas registradas", 16, false);
        action(content, "Para revisar", () -> {
            reviewing = true;
            render();
        }, reviewing);
        action(content, "Histórico", () -> {
            reviewing = false;
            render();
        }, !reviewing);
        boolean shown = false;
        for (JSONObject attempt : reviewing ? latest.values() : history) {
            if (reviewing && attempt.optInt("score") >= attempt.optInt("total")) continue;
            shown = true;
            LinearLayout box = card(content, reviewing);
            paragraph(box, attempt.optString("title"), 18, true);
            paragraph(box, score(attempt), 15, false);
            String date = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, new Locale("pt", "BR"))
                .format(new Date(attempt.optLong("at")));
            paragraph(box, date, 14, false);
            action(box, reviewing ? "Revisar erros" : "Ver respostas", () -> {
                selected = attempt;
                errorsOnly = reviewing;
                render();
            }, false);
        }
        if (!shown) paragraph(content, "A última tentativa de cada módulo praticado está sem erros.", 16, false);
    }

    private void review() {
        LinearLayout content = page();
        heading(content, selected.optString("title"), 35);
        paragraph(content, score(selected), 16, false);
        String module = selected.optString("lesson");
        var lesson = store.find(module);
        var answers = StudyReview.answers(selected, lesson);
        if (answers.isEmpty()) {
            paragraph(content, "O resultado está salvo. Os detalhes desta tentativa estão indisponíveis.", 16, false);
        } else {
            action(content, errorsOnly ? "Mostrar todas as respostas" : "Mostrar só os erros", () -> {
                errorsOnly = !errorsOnly;
                render();
            }, false);
            boolean shown = false;
            for (var answer : answers) {
                if (errorsOnly && answer.correct()) continue;
                shown = true;
                LinearLayout box = card(content, !answer.correct());
                paragraph(box, answer.question(), 17, true);
                paragraph(box, "Você marcou " + answer.selected(), 16, false);
                if (!answer.correct()) paragraph(box, "Resposta correta " + answer.expected(), 16, true);
                paragraph(box, answer.explanation(), 15, false);
            }
            if (!shown) paragraph(content, "Nenhum erro nesta tentativa.", 16, false);
        }
        if (lesson != null) action(content, "Revisitar módulo", () -> destination("lesson/" + module), true);
    }

    private String score(JSONObject attempt) {
        return attempt.optInt("score") + " de " + attempt.optInt("total") + " acertos";
    }

    private void destination(String screen) {
        setResult(RESULT_OK, new Intent().putExtra(DESTINATION, screen));
        finish();
    }

    @Override public void onBackPressed() {
        if (selected == null) super.onBackPressed();
        else {
            selected = null;
            render();
        }
    }
}
