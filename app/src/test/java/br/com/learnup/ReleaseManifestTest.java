package br.com.learnup;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ReleaseManifestTest {
    private static final String TAG = "v0.1.0-beta.2";
    private static final String BASE = "https://github.com/Hailton-Reis/LearnUp/releases/download/" + TAG + "/";
    private static final String APK = "LearnUp-0.1.0-beta.2.apk";

    private JSONObject manifest() throws Exception {
        return new JSONObject().put("applicationId", BuildConfig.APPLICATION_ID)
            .put("versionCode", 3).put("version", "0.1.0-beta.2").put("minSdk", 26)
            .put("apk", APK).put("sha256", "a".repeat(64)).put("size", 3050000);
    }

    private JSONObject release(String url) throws Exception {
        return new JSONObject().put("tag_name", TAG).put("prerelease", true)
            .put("assets", new JSONArray().put(new JSONObject().put("name", APK)
                .put("size", 3050000).put("browser_download_url", url)));
    }

    @Test public void acceptsCompatibleNewVersionInItsChannel() throws Exception {
        var update = Releases.parse(release(BASE + APK), manifest(), BASE, 2, 34, true);
        assertNotNull(update);
        assertEquals(3, update.code());
        assertNull(Releases.parse(release(BASE + APK), manifest(), BASE, 2, 34, false));
        assertNull(Releases.parse(release(BASE + APK), manifest(), BASE, 3, 34, true));
    }

    @Test public void rejectsWrongAppAndDownloadOrigin() throws Exception {
        assertNull(Releases.parse(release(BASE + APK), manifest().put("applicationId", "br.com.other"),
            BASE, 2, 34, true));
        assertNull(Releases.parse(release("https://example.org/" + APK), manifest(), BASE, 2, 34, true));
    }

    @Test public void rejectsIncompatibleOrInconsistentManifest() throws Exception {
        assertNull(Releases.parse(release(BASE + APK), manifest().put("minSdk", 35), BASE, 2, 34, true));
        assertNull(Releases.parse(release(BASE + APK), manifest().put("size", 3000000), BASE, 2, 34, true));
        assertNull(Releases.parse(release(BASE + APK), manifest().put("sha256", "invalid"), BASE, 2, 34, true));
    }
}
