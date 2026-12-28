package br.com.learnup;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Locale;

final class Releases {
    private static final long MAX_APK = 128L * 1024 * 1024;

    record Update(long code, String version, String fileName, String url, String hash, long size) {}

    static Update check(boolean experimental) throws Exception {
        String repo = BuildConfig.RELEASE_REPO;
        if (repo.isEmpty()) throw new IllegalStateException("release source not configured");
        Update newest = null;
        for (int page = 1; page <= 3; page++) {
            HttpURLConnection connection = open("https://api.github.com/repos/" + repo
                + "/releases?per_page=20&page=" + page);
            JSONArray releases;
            try {
                int code = connection.getResponseCode();
                if (code != 200) throw new Network.RequestFailure(code);
                try (var reader = new BufferedReader(new InputStreamReader(connection.getInputStream(),
                    java.nio.charset.StandardCharsets.UTF_8))) {
                    StringBuilder json = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (json.length() + line.length() > 2_000_000) throw new IOException("response limit");
                        json.append(line);
                    }
                    releases = new JSONArray(json.toString());
                }
            } finally {
                connection.disconnect();
            }
            for (int i = 0; i < releases.length(); i++) {
                JSONObject release = releases.getJSONObject(i);
                String tag = release.optString("tag_name");
                if (!tag.matches("v[0-9]+\\.[0-9]+\\.[0-9]+(?:-[0-9A-Za-z.-]+)?")
                    || release.optBoolean("draft")
                    || (!experimental && (release.optBoolean("prerelease") || tag.contains("-")))) continue;
                JSONArray assets = release.getJSONArray("assets");
                JSONObject manifestAsset = asset(assets, "manifest.json");
                if (manifestAsset == null || manifestAsset.optLong("size") > 65536) continue;
                String prefix = "https://github.com/" + repo + "/releases/download/" + tag + "/";
                String manifestUrl = manifestAsset.getString("browser_download_url");
                if (!manifestUrl.equals(prefix + "manifest.json")) continue;
                Update candidate;
                try {
                    JSONObject manifest = Network.json(followAssets(manifestUrl), "GET", null,
                        null, null, null, 65536);
                    candidate = parse(release, manifest, prefix, BuildConfig.VERSION_CODE,
                        android.os.Build.VERSION.SDK_INT, experimental);
                } catch (org.json.JSONException | Network.RequestFailure invalid) {
                    if (invalid instanceof Network.RequestFailure failure && failure.code != 404) {
                        throw failure;
                    }
                    continue;
                }
                if (candidate != null && (newest == null || candidate.code() > newest.code())) {
                    newest = candidate;
                }
            }
            if (releases.length() < 20) break;
        }
        return newest;
    }

    static Update parse(JSONObject release, JSONObject manifest, String prefix, int currentCode,
                        int deviceSdk, boolean experimental) throws org.json.JSONException {
        String tag = release.optString("tag_name");
        if (!tag.matches("v[0-9]+\\.[0-9]+\\.[0-9]+(?:-[0-9A-Za-z.-]+)?")
            || release.optBoolean("draft")
            || (!experimental && (release.optBoolean("prerelease") || tag.contains("-")))) return null;
        long code = manifest.optLong("versionCode");
        int minSdk = manifest.optInt("minSdk", Integer.MAX_VALUE);
        if (code <= currentCode || code > Integer.MAX_VALUE
            || !BuildConfig.APPLICATION_ID.equals(manifest.optString("applicationId"))
            || !tag.equals("v" + manifest.optString("version"))
            || minSdk < 1 || minSdk > deviceSdk) return null;
        String name = manifest.optString("apk");
        String hash = manifest.optString("sha256");
        long size = manifest.optLong("size");
        if (!name.matches("[a-zA-Z0-9._-]+\\.apk") || !hash.matches("[a-fA-F0-9]{64}")
            || size <= 0 || size > MAX_APK) return null;
        JSONObject apk = asset(release.getJSONArray("assets"), name);
        if (apk == null || apk.optLong("size") != size
            || !apk.optString("browser_download_url").equals(prefix + name)) return null;
        return new Update(code, tag.substring(1), name, prefix + name, hash, size);
    }

    private static JSONObject asset(JSONArray array, String name) {
        for (int i = 0; i < array.length(); i++) {
            JSONObject asset = array.optJSONObject(i);
            if (asset != null && asset.optString("name").equals(name)) return asset;
        }
        return null;
    }

    static File download(Context context, Update update) throws Exception {
        File folder = new File(context.getCacheDir(), "updates");
        if (!folder.isDirectory() && !folder.mkdirs()) throw new IOException("update folder");
        File temp = new File(folder, "download.part.apk");
        File apk = new File(folder, update.fileName());
        HttpURLConnection connection = open(followAssets(update.url()));
        try {
            MessageDigest hash = MessageDigest.getInstance("SHA-256");
            try (var input = connection.getInputStream(); var output = new FileOutputStream(temp)) {
                byte[] buffer = new byte[32768];
                long size = 0;
                int count;
                while ((count = input.read(buffer)) != -1) {
                    size += count;
                    if (size > update.size()) throw new IOException("size");
                    hash.update(buffer, 0, count);
                    output.write(buffer, 0, count);
                }
                if (size != update.size() || !hex(hash.digest()).equalsIgnoreCase(update.hash())) {
                    throw new IOException("integrity");
                }
            }
            PackageManager manager = context.getPackageManager();
            PackageInfo archive = manager.getPackageArchiveInfo(temp.getPath(), PackageManager.GET_SIGNATURES);
            PackageInfo installed = manager.getPackageInfo(context.getPackageName(), PackageManager.GET_SIGNATURES);
            if (archive == null || !context.getPackageName().equals(archive.packageName)
                || archive.versionCode != update.code() || archive.signatures == null
                || archive.signatures.length != 1 || !Arrays.equals(archive.signatures, installed.signatures)) {
                throw new IOException("apk metadata");
            }
            if (apk.exists() && !apk.delete()) throw new IOException("old apk");
            if (!temp.renameTo(apk)) throw new IOException("rename");
            return apk;
        } finally {
            connection.disconnect();
            if (temp.exists()) temp.delete();
        }
    }

    private static String hex(byte[] value) {
        StringBuilder text = new StringBuilder();
        for (byte item : value) text.append(String.format(Locale.ROOT, "%02x", item & 255));
        return text.toString();
    }

    private static HttpURLConnection open(String address) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(12000);
        connection.setReadTimeout(30000);
        return connection;
    }

    private static String followAssets(String address) throws Exception {
        URL url = new URL(address);
        for (int i = 0; i < 4; i++) {
            String host = url.getHost().toLowerCase(Locale.ROOT);
            if (!url.getProtocol().equals("https") || url.getUserInfo() != null
                || (url.getPort() != -1 && url.getPort() != 443)
                || (!host.equals("github.com") && !host.equals("release-assets.githubusercontent.com")
                    && !host.equals("objects.githubusercontent.com"))) throw new IOException("asset host");
            HttpURLConnection connection = open(url.toString());
            try {
                connection.setRequestMethod("HEAD");
                int code = connection.getResponseCode();
                if (code == 200) return url.toString();
                String location = connection.getHeaderField("Location");
                if (code < 300 || code >= 400 || location == null) throw new IOException("asset");
                url = new URL(url, location);
            } finally {
                connection.disconnect();
            }
        }
        throw new IOException("asset redirects");
    }

    private Releases() {}
}
