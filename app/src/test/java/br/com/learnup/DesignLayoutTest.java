package br.com.learnup;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w360dp-h800dp-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DesignLayoutTest {
    @Test public void packagesRasterBrandAndKeepsNavigationAndStudyVisible() throws Exception {
        var controller = Robolectric.buildActivity(MainActivity.class).setup();
        try {
            View content = controller.get().findViewById(android.R.id.content);
            layout(content, 360, 800);
            ImageView mark = firstImage(content);
            assertNotNull(mark);
            assertTrue(mark.getDrawable() instanceof BitmapDrawable);
            assertNotNull(RuntimeEnvironment.getApplication().getDrawable(R.mipmap.learnup_launcher));
            for (String name : new String[]{"Início", "Trilhas", "Progresso", "Ajustes"}) {
                TextView nav = text(content, name);
                assertNotNull(name, nav);
                assertTrue(nav.getMeasuredWidth() >= 48);
                assertTrue(nav.getMeasuredHeight() >= 48);
            }

            String previewFolder = System.getenv("LEARNUP_VISUAL_PREVIEW_DIR");
            preview(content, previewFolder, "LearnUp-inicio.png", 360, 800);
            TextView start = text(content, "Começar a estudar");
            assertNotNull(start);
            assertTrue(start.performClick());
            layout(content, 360, 800);
            assertNotNull(text(content, "LEITURA 1 DE 3"));
            preview(content, previewFolder, "LearnUp-leitura.png", 360, 800);
        } finally {
            controller.pause().stop().destroy();
        }
    }

    private static void layout(View content, int width, int height) {
        content.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        content.layout(0, 0, width, height);
    }

    private static void preview(View content, String folder, String name, int width, int height) throws Exception {
        if (folder == null || folder.isEmpty()) return;
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
            .idleFor(420, java.util.concurrent.TimeUnit.MILLISECONDS);
        Bitmap image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        content.draw(new Canvas(image));
        try (var output = new FileOutputStream(new File(folder, name))) {
            assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, output));
        } finally {
            image.recycle();
        }
    }

    private static ImageView firstImage(View root) {
        if (root instanceof ImageView image) return image;
        if (root instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                ImageView match = firstImage(group.getChildAt(i));
                if (match != null) return match;
            }
        }
        return null;
    }

    private static TextView text(View root, String label) {
        if (root instanceof TextView item && label.contentEquals(item.getText())) return item;
        if (root instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView match = text(group.getChildAt(i), label);
                if (match != null) return match;
            }
        }
        return null;
    }
}
