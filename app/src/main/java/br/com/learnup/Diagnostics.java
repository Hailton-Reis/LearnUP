package br.com.learnup;

import android.content.Context;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

final class Diagnostics {
    private final Context context;

    Diagnostics(Context context) {
        this.context = context.getApplicationContext();
    }

    synchronized void event(String component, String result) {
        if (!component.matches("[a-z_]{1,40}") || !result.matches("[a-zA-Z0-9_]{1,60}")) return;
        try {
            JSONArray next = new JSONArray();
            JSONArray existing = events();
            long cutoff = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000;
            for (int i = Math.max(0, existing.length() - 199); i < existing.length(); i++) {
                JSONObject entry = existing.optJSONObject(i);
                if (entry != null && entry.optLong("at") >= cutoff) next.put(entry);
            }
            next.put(new JSONObject().put("at", System.currentTimeMillis())
                .put("component", component).put("result", result));
            context.getSharedPreferences("diagnostics", 0).edit().putString("events", next.toString()).commit();
        } catch (Exception ignored) {
            // Diagnostic storage must never interrupt a study action.
        }
    }

    private JSONArray events() throws Exception {
        return new JSONArray(context.getSharedPreferences("diagnostics", 0).getString("events", "[]"));
    }

    synchronized File export(boolean recovery, int lessons, int attempts) throws Exception {
        File folder = new File(context.getCacheDir(), "outgoing");
        if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException("export folder");
        File report = new File(folder, "LearnUp-diagnostico.zip");
        try (ZipOutputStream output = new ZipOutputStream(new FileOutputStream(report))) {
            JSONObject manifest = new JSONObject().put("format", 1)
                .put("version", BuildConfig.VERSION_NAME).put("androidApi", Build.VERSION.SDK_INT)
                .put("arch", new JSONArray(java.util.Arrays.asList(Build.SUPPORTED_ABIS)))
                .put("recovery", recovery).put("lessonCount", lessons).put("attemptCount", attempts)
                .put("storageFreeMb", context.getFilesDir().getUsableSpace() / (1024 * 1024))
                .put("eventsIncluded", "last 200 entries, up to 7 days");
            write(output, "manifesto.json", manifest.toString(2));
            write(output, "eventos.json", events().toString(2));
        }
        return report;
    }

    private static void write(ZipOutputStream stream, String name, String content) throws IOException {
        stream.putNextEntry(new ZipEntry(name));
        stream.write(content.getBytes(StandardCharsets.UTF_8));
        stream.closeEntry();
    }
}
