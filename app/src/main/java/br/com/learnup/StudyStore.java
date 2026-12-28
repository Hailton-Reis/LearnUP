package br.com.learnup;

import android.content.Context;
import android.util.AtomicFile;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

final class StudyStore {
    private final AtomicFile file;
    private final AtomicFile previous;
    private final AtomicFile incident;
    private JSONObject state;
    private final JSONArray bundled;
    boolean recovery;

    StudyStore(Context context) throws IOException, JSONException {
        file = new AtomicFile(new File(context.getFilesDir(), "study.json"));
        previous = new AtomicFile(new File(context.getFilesDir(), "study.previous.json"));
        incident = new AtomicFile(new File(context.getFilesDir(), "study.recovery-original.json"));
        try (InputStream input = context.getAssets().open("lessons.json")) {
            bundled = new JSONArray(new String(readAsset(input), StandardCharsets.UTF_8));
        }
        if (bundled.length() == 0) throw new JSONException("Empty study library");
        Set<String> bundledIds = new HashSet<>();
        for (int i = 0; i < bundled.length(); i++) {
            JSONObject lesson = bundled.getJSONObject(i);
            validateLesson(lesson);
            if (!bundledIds.add(lesson.getString("id"))) throw new JSONException("Duplicate lesson");
        }
        try {
            state = new JSONObject(new String(file.readFully(), StandardCharsets.UTF_8));
            validateSnapshot(state);
            UUID.fromString(state.getString("device"));
        } catch (FileNotFoundException absent) {
            state = empty();
        } catch (IOException | JSONException | IllegalArgumentException damaged) {
            state = empty();
            recovery = true;
        }
    }

    private static byte[] readAsset(InputStream input) throws IOException {
        var output = new java.io.ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int count;
        while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
        return output.toByteArray();
    }

    private static JSONObject empty() throws JSONException {
        return new JSONObject().put("schema", 1).put("device", UUID.randomUUID().toString())
            .put("attempts", new JSONArray()).put("lessons", new JSONArray())
            .put("reading", new JSONObject());
    }

    synchronized List<JSONObject> lessons() {
        List<JSONObject> items = new ArrayList<>();
        append(items, bundled);
        append(items, state.optJSONArray("lessons"));
        return items;
    }

    private static void append(List<JSONObject> items, JSONArray array) {
        for (int i = 0; i < array.length(); i++) items.add(array.optJSONObject(i));
    }

    synchronized List<JSONObject> attempts() {
        List<JSONObject> items = new ArrayList<>();
        append(items, state.optJSONArray("attempts"));
        items.sort((first, second) -> Long.compare(second.optLong("at"), first.optLong("at")));
        return items;
    }

    synchronized JSONObject find(String id) {
        for (JSONObject lesson : lessons()) if (lesson.optString("id").equals(id)) return lesson;
        return null;
    }

    synchronized int position(String id) {
        JSONObject entry = state.optJSONObject("reading").optJSONObject(id);
        return entry == null ? 0 : entry.optInt("section");
    }

    synchronized void savePosition(String id, int section) throws Exception {
        JSONObject next = snapshot();
        next.getJSONObject("reading").put(id, new JSONObject().put("section", section)
            .put("at", System.currentTimeMillis()));
        commit(next);
    }

    synchronized void record(JSONObject lesson, int points, JSONArray answers) throws Exception {
        JSONObject next = snapshot();
        next.getJSONArray("attempts").put(new JSONObject()
            .put("id", UUID.randomUUID().toString()).put("lesson", lesson.getString("id"))
            .put("title", lesson.getString("title")).put("score", points)
            .put("total", answers.length()).put("answers", answers)
            .put("questions", lesson.getJSONArray("questions")).put("at", System.currentTimeMillis()));
        commit(next);
    }

    synchronized void publish(JSONObject lesson) throws Exception {
        validateLesson(lesson);
        JSONObject next = snapshot();
        next.getJSONArray("lessons").put(lesson);
        commit(next);
    }

    synchronized JSONObject snapshot() throws JSONException {
        return new JSONObject(state.toString());
    }

    synchronized void merge(List<JSONObject> copies) throws Exception {
        JSONObject next = snapshot();
        for (JSONObject copy : copies) {
            validateSnapshot(copy);
            mergeRecords(next.getJSONArray("attempts"), copy.getJSONArray("attempts"));
            mergeRecords(next.getJSONArray("lessons"), copy.getJSONArray("lessons"));
            JSONObject reading = next.getJSONObject("reading");
            JSONObject source = copy.getJSONObject("reading");
            var keys = source.keys();
            while (keys.hasNext()) {
                String id = keys.next();
                JSONObject incoming = source.getJSONObject(id);
                JSONObject existing = reading.optJSONObject(id);
                if (existing == null || incoming.getLong("at") > existing.getLong("at")
                    || (incoming.getLong("at") == existing.getLong("at")
                        && incoming.getInt("section") > existing.getInt("section"))) reading.put(id, incoming);
            }
        }
        commit(next);
    }

    private static void mergeRecords(JSONArray target, JSONArray source) throws Exception {
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < target.length(); i++) ids.add(target.getJSONObject(i).getString("id"));
        for (int i = 0; i < source.length(); i++) {
            JSONObject entry = source.getJSONObject(i);
            if (ids.add(entry.getString("id"))) target.put(entry);
        }
    }

    private static void validateSnapshot(JSONObject copy) throws JSONException {
        if (copy.getInt("schema") != 1) throw new JSONException("schema");
        JSONArray lessons = copy.getJSONArray("lessons");
        for (int i = 0; i < lessons.length(); i++) validateLesson(lessons.getJSONObject(i));
        JSONArray attempts = copy.getJSONArray("attempts");
        for (int i = 0; i < attempts.length(); i++) {
            JSONObject entry = attempts.getJSONObject(i);
            bounded(entry, "id", 100);
            bounded(entry, "title", 120);
            bounded(entry, "lesson", 100);
            int total = entry.getInt("total");
            if (total < 1 || entry.getInt("score") < 0 || entry.getInt("score") > total) {
                throw new JSONException("attempt");
            }
            entry.getLong("at");
        }
        JSONObject reading = copy.getJSONObject("reading");
        var keys = reading.keys();
        while (keys.hasNext()) {
            JSONObject entry = reading.getJSONObject(keys.next());
            if (entry.getInt("section") < 0) throw new JSONException("section");
            entry.getLong("at");
        }
    }

    static void validateLesson(JSONObject lesson) throws JSONException {
        bounded(lesson, "id", 100);
        bounded(lesson, "title", 120);
        bounded(lesson, "summary", 350);
        bounded(lesson, "category", 50);
        int minutes = lesson.getInt("minutes");
        if (minutes < 1 || minutes > 90) throw new JSONException("minutes");
        JSONArray sections = lesson.getJSONArray("sections");
        JSONArray questions = lesson.getJSONArray("questions");
        if (sections.length() < 2 || sections.length() > 8 || questions.length() < 2
            || questions.length() > 12) throw new JSONException("length");
        for (int i = 0; i < sections.length(); i++) {
            bounded(sections.getJSONObject(i), "heading", 100);
            bounded(sections.getJSONObject(i), "body", 2000);
        }
        for (int i = 0; i < questions.length(); i++) {
            JSONObject q = questions.getJSONObject(i);
            bounded(q, "prompt", 500);
            bounded(q, "explanation", 700);
            JSONArray options = q.getJSONArray("options");
            Set<String> unique = new HashSet<>();
            if (options.length() < 2 || options.length() > 5 || q.getInt("answer") < 0
                || q.getInt("answer") >= options.length()) throw new JSONException("options");
            for (int j = 0; j < options.length(); j++) {
                Object value = options.get(j);
                if (!(value instanceof String option) || option.trim().isEmpty() || option.length() > 250
                    || !unique.add(option.trim().toLowerCase(java.util.Locale.ROOT))) {
                    throw new JSONException("option");
                }
            }
        }
    }

    private static void bounded(JSONObject json, String field, int max) throws JSONException {
        Object value = json.get(field);
        if (!(value instanceof String str) || str.trim().isEmpty() || str.length() > max) {
            throw new JSONException(field);
        }
    }

    synchronized boolean hasPrevious() {
        return recovery && previous.getBaseFile().isFile();
    }

    synchronized void restorePrevious() throws Exception {
        if (!recovery) throw new IOException("not in recovery");
        byte[] backup = previous.readFully();
        JSONObject restored = new JSONObject(new String(backup, StandardCharsets.UTF_8));
        validateSnapshot(restored);
        UUID.fromString(restored.getString("device"));
        write(incident, file.readFully());
        write(file, backup);
        state = restored;
        recovery = false;
    }

    private void commit(JSONObject next) throws Exception {
        if (recovery) throw new IOException("recovery");
        if (file.getBaseFile().exists()) write(previous, state.toString().getBytes(StandardCharsets.UTF_8));
        write(file, next.toString().getBytes(StandardCharsets.UTF_8));
        state = next;
    }

    private static void write(AtomicFile destination, byte[] bytes) throws IOException {
        FileOutputStream output = destination.startWrite();
        try {
            output.write(bytes);
            destination.finishWrite(output);
        } catch (IOException | RuntimeException error) {
            destination.failWrite(output);
            throw error;
        }
    }
}
