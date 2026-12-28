package br.com.learnup;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.IntentSender;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import com.google.android.gms.auth.api.identity.AuthorizationRequest;
import com.google.android.gms.auth.api.identity.Identity;
import com.google.android.gms.common.api.Scope;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public final class MainActivity extends Activity {
    private static final int PAPER = 0xFFF4F6EF;
    private static final int INK = 0xFF132E28;
    private static final int MUTED = 0xFF435E54;
    private static final int LINE = 0xFFDCE5DA;
    private static final int WHITE = 0xFFFEFFFA;
    private static final int SOFT = 0xFFE1EFE4;
    private static final int MINT = 0xFF95F0C0;
    private static final int ON_DARK = 0xFFDBEEE1;
    private static final int CLAY = 0xFF9B4029;
    private static final int PEACH = 0xFFFCECE3;
    private static final int DRIVE = 611;
    private static final int GEMINI = 612;
    private static final int INSTALL = 613;
    private static final int PROGRESS = 615;
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();

    private StudyStore store;
    private Diagnostics diagnostics;
    private SharedPreferences settings;
    private LinearLayout root;
    private LinearLayout content;
    private String renderedScreen;
    private Typeface bodyFont;
    private Typeface emphasisFont;
    private Typeface titleFont;
    private String screen = "home";
    private JSONObject active;
    private int section;
    private int question;
    private int score;
    private int chosen = -1;
    private JSONArray answers;
    private String status = "";
    private String generationSubject;
    private String project;
    private String model;
    private boolean busy;
    private boolean attemptedSave;
    private File pendingApk;
    private int simulatedPages;
    private int simulatedRows;
    private int simulatedRuns;
    private boolean sapFirst;
    private boolean sapSecond;
    private boolean sapDeduplicate;

    @Override public void onCreate(Bundle savedState) {
        super.onCreate(savedState);
        setTitle("LearnUp");
        bodyFont = new Typeface.Builder(getAssets(), "fonts/dm_sans.ttf")
            .setFontVariationSettings("'wght' 430").build();
        emphasisFont = new Typeface.Builder(getAssets(), "fonts/dm_sans.ttf")
            .setFontVariationSettings("'wght' 680").build();
        titleFont = Typeface.createFromAsset(getAssets(), "fonts/instrument_serif.ttf");
        settings = getSharedPreferences("settings", MODE_PRIVATE);
        diagnostics = new Diagnostics(this);
        try {
            store = new StudyStore(this);
            diagnostics.event("startup", store.recovery ? "recovery" : "ready");
        } catch (Exception error) {
            diagnostics.event("startup", error.getClass().getSimpleName());
        }
        if (store == null || store.recovery) screen = "tools";
        render();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout row() {
        LinearLayout layout = new LinearLayout(this);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    private GradientDrawable background(int fill, int stroke, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(radius));
        if (stroke != 0) drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private void gap(LinearLayout parent, int height) {
        View spacer = new View(this);
        parent.addView(spacer, new LinearLayout.LayoutParams(1, dp(height)));
    }

    private TextView text(LinearLayout target, String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setLineSpacing(dp(3), 1f);
        view.setTypeface(bold ? emphasisFont : bodyFont);
        target.addView(view);
        return view;
    }

    private void kicker(LinearLayout target, String value, int color) {
        text(target, value, 11, color, true).setLetterSpacing(0.105f);
    }

    private void headline(LinearLayout target, String value, int size, int color) {
        TextView title = text(target, value, size, color, false);
        title.setTypeface(titleFont);
        title.setIncludeFontPadding(false);
        title.setLineSpacing(dp(4), 1f);
    }

    private Button action(LinearLayout target, String label, Runnable task, int fill, int color) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(color);
        button.setTextSize(15);
        button.setTypeface(emphasisFont);
        button.setElevation(0);
        button.setStateListAnimator(null);
        button.setAllCaps(false);
        button.setMinHeight(dp(49));
        button.setMinimumHeight(dp(49));
        button.setPadding(dp(16), dp(10), dp(16), dp(10));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22000000),
            background(fill, fill == WHITE ? LINE : 0, 14), null));
        button.setOnClickListener(view -> task.run());
        var params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(8);
        target.addView(button, params);
        return button;
    }

    private LinearLayout panel(LinearLayout target, int fill, int stroke) {
        LinearLayout box = column();
        box.setPadding(dp(19), dp(19), dp(19), dp(19));
        box.setBackground(background(fill, stroke, 23));
        var params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(12);
        target.addView(box, params);
        return box;
    }

    private void go(String destination) {
        if ("progress".equals(destination)) {
            startActivityForResult(ProgressActivity.intentFor(this), PROGRESS);
            return;
        }
        screen = destination;
        render();
    }

    private void render() {
        boolean newScreen = !screen.equals(renderedScreen);
        renderedScreen = screen;
        root = column();
        root.setBackgroundColor(PAPER);
        setContentView(root);

        LinearLayout header = row();
        header.setPadding(dp(20), dp(10), dp(20), dp(12));
        header.setBackgroundColor(PAPER);
        ImageView mark = new ImageView(this);
        mark.setImageResource(R.drawable.learnup_brand);
        mark.setBackground(background(getColor(R.color.learnup_icon_ground), 0, 12));
        mark.setClipToOutline(true);
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        header.addView(mark, new LinearLayout.LayoutParams(dp(44), dp(44)));
        TextView brand = new TextView(this);
        brand.setText(R.string.app_name);
        brand.setTextSize(25);
        brand.setTextColor(INK);
        brand.setTypeface(emphasisFont);
        brand.setLetterSpacing(-0.045f);
        var name = new LinearLayout.LayoutParams(0, -2, 1);
        name.leftMargin = dp(9);
        header.addView(brand, name);
        if (screen.equals("lesson") || screen.equals("quiz") || screen.equals("lab")) {
            Button back = new Button(this);
            back.setText(R.string.back);
            back.setTextColor(INK);
            back.setAllCaps(false);
            back.setTypeface(emphasisFont);
            back.setPadding(dp(14), 0, dp(14), 0);
            back.setElevation(0);
            back.setStateListAnimator(null);
            back.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22000000),
                background(SOFT, 0, 13), null));
            back.setMinHeight(dp(48));
            back.setOnClickListener(v -> onBackPressed());
            header.addView(back);
        }
        root.addView(header);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        content = column();
        content.setPadding(dp(20), dp(10), dp(20), dp(24));
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        switch (screen) {
            case "library" -> library();
            case "lesson" -> lesson();
            case "quiz" -> quiz();
            case "lab" -> lab();
            case "tools" -> tools();
            default -> home();
        }
        if (!screen.equals("lesson") && !screen.equals("quiz") && !screen.equals("lab")) navigation();
        if (newScreen && ValueAnimator.areAnimatorsEnabled()) {
            content.setAlpha(0.72f);
            content.setTranslationY(dp(7));
            content.animate().alpha(1f).translationY(0f).setDuration(185)
                .setInterpolator(new DecelerateInterpolator()).start();
        }
    }

    private InterfaceGraphic graphic(InterfaceGraphic.Shape shape, int color, int size) {
        InterfaceGraphic item = new InterfaceGraphic(shape, color);
        item.setBounds(0, 0, dp(size), dp(size));
        return item;
    }

    private void navigation() {
        View separator = new View(this);
        separator.setBackgroundColor(LINE);
        root.addView(separator, new LinearLayout.LayoutParams(-1, dp(1)));

        LinearLayout nav = row();
        nav.setPadding(dp(10), dp(8), dp(10), dp(9));
        nav.setBackgroundColor(WHITE);
        String[] labels = {"Início", "Trilhas", "Progresso", "Ajustes"};
        String[] destinations = {"home", "library", "progress", "tools"};
        InterfaceGraphic.Shape[] icons = {InterfaceGraphic.Shape.HOME, InterfaceGraphic.Shape.BOOK,
            InterfaceGraphic.Shape.CHART, InterfaceGraphic.Shape.SETTINGS};
        for (int i = 0; i < labels.length; i++) {
            String destination = destinations[i];
            boolean selected = screen.equals(destination);
            int color = selected ? INK : MUTED;
            TextView tab = new TextView(this);
            tab.setText(labels[i]);
            tab.setTextSize(12);
            tab.setTypeface(selected ? emphasisFont : bodyFont);
            tab.setGravity(Gravity.CENTER);
            tab.setTextColor(color);
            tab.setPadding(dp(2), dp(8), dp(2), dp(7));
            tab.setMinHeight(dp(58));
            tab.setCompoundDrawablePadding(dp(4));
            tab.setCompoundDrawables(null, graphic(icons[i], color, 19), null, null);
            tab.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22000000),
                background(selected ? SOFT : WHITE, 0, 17), null));
            tab.setOnClickListener(view -> go(destination));
            tab.setFocusable(true);
            tab.setSelected(selected);
            var params = new LinearLayout.LayoutParams(0, -2, 1);
            params.setMargins(dp(2), 0, dp(2), 0);
            nav.addView(tab, params);
        }
        root.addView(nav);
    }

    private LinearLayout homeHero() {
        FrameLayout surround = new FrameLayout(this);
        GradientDrawable field = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{0xFF102C26, 0xFF235246});
        field.setCornerRadius(dp(30));
        surround.setBackground(field);
        surround.setClipToOutline(true);
        content.addView(surround, new LinearLayout.LayoutParams(-1, -2));

        View contours = new View(this) {
            private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                float width = getWidth();
                float height = getHeight();
                ink.setColor(0x2495F0C0);
                ink.setStrokeWidth(dp(1));
                ink.setStyle(Paint.Style.STROKE);
                for (int i = 0; i < 6; i++) {
                    float shift = i * dp(13);
                    Path path = new Path();
                    path.moveTo(width + dp(34), -dp(10) + shift);
                    path.cubicTo(width * .52f, -dp(32) + shift, width * .91f, height * .44f + shift,
                        width + dp(5), height * .48f + shift);
                    canvas.drawPath(path, ink);
                }
            }
        };
        contours.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        surround.addView(contours, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout inner = column();
        inner.setPadding(dp(22), dp(21), dp(22), dp(20));
        surround.addView(inner, new FrameLayout.LayoutParams(-1, -2));
        return inner;
    }

    private void meter(LinearLayout target, int count, int total, int fill, int track, boolean motion) {
        StudyMeter view = new StudyMeter(this, count, total, fill, track, motion);
        var spec = new LinearLayout.LayoutParams(-1, dp(6));
        spec.topMargin = dp(7);
        target.addView(view, spec);
    }

    private void home() {
        if (store == null || store.recovery) {
            headline(content, "Recuperação", 36, INK);
            text(content, "A biblioteca precisa ser verificada.", 16, MUTED, false);
            action(content, "Abrir diagnóstico", () -> go("tools"), INK, WHITE);
            return;
        }
        List<JSONObject> items = store.lessons();
        var practiced = new java.util.HashSet<String>();
        for (JSONObject attempt : store.attempts()) practiced.add(attempt.optString("lesson"));
        int completed = 0;
        for (JSONObject lesson : items) if (practiced.contains(lesson.optString("id"))) completed++;

        LinearLayout hero = homeHero();
        kicker(hero, "TRILHA DE AUTOMAÇÃO", MINT);
        gap(hero, 9);
        headline(hero, "Automação de rotinas de trabalho", 38, WHITE);
        gap(hero, 11);
        text(hero, "Trabalhe com Excel, relatórios do SAP e dados de APIs para o Power BI.",
            15, ON_DARK, false);
        gap(hero, 14);
        text(hero, completed + " de " + items.size() + " módulos praticados", 13, ON_DARK, true);
        meter(hero, completed, items.size(), MINT, 0xFF41675A, true);
        gap(hero, 11);
        String last = settings.getString("lastLesson", "");
        JSONObject next = store.find(last);
        boolean resumed = next != null;
        if (next == null) next = store.lessons().get(0);
        JSONObject first = next;
        action(hero, resumed ? "Continuar em " + first.optString("title") : "Começar a estudar",
            () -> open(first), MINT, INK);

        gap(content, 24);
        headline(content, "Explore a trilha", 33, INK);
        for (int i = 0; i < Math.min(items.size(), 4); i++) lessonCard(items.get(i));
        action(content, "Ver todos os módulos", () -> go("library"), WHITE, INK);
    }

    private void library() {
        headline(content, "Trilhas de estudo", 35, INK);
        text(content, "Abra um módulo e explore os assuntos relacionados.", 15, MUTED, false);
        if (store == null || store.recovery) {
            action(content, "Abrir diagnóstico", () -> go("tools"), WHITE, INK);
            return;
        }
        for (JSONObject item : store.lessons()) lessonCard(item);
        if (BuildConfig.GOOGLE_ENABLED) {
            action(content, "Criar módulo com Gemini", this::generationDialog, INK, WHITE);
        }
    }

    private void lessonCard(JSONObject item) {
        LinearLayout box = panel(content, WHITE, LINE);
        box.setBackground(new RippleDrawable(ColorStateList.valueOf(0x15133228),
            background(WHITE, LINE, 21), null));
        Runnable enter = () -> open(item);
        box.setOnClickListener(view -> enter.run());
        box.setFocusable(true);

        LinearLayout contents = row();
        box.addView(contents, new LinearLayout.LayoutParams(-1, -2));
        FrameLayout badge = new FrameLayout(this);
        badge.setBackground(background(SOFT, 0, 14));
        View icon = new View(this) {
            private final InterfaceGraphic symbol = graphic(moduleShape(item.optString("id")), INK, 22);
            @Override protected void onDraw(Canvas canvas) { symbol.draw(canvas); }
        };
        badge.addView(icon, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        contents.addView(badge, new LinearLayout.LayoutParams(dp(45), dp(45)));

        LinearLayout details = column();
        var fit = new LinearLayout.LayoutParams(0, -2, 1f);
        fit.leftMargin = dp(13);
        fit.rightMargin = dp(8);
        contents.addView(details, fit);
        kicker(details, item.optString("category") + "  ·  " + item.optInt("minutes") + " MIN", MUTED);
        gap(details, 3);
        text(details, item.optString("title"), 17, INK, true);
        gap(details, 3);
        text(details, item.optString("summary"), 14, MUTED, false);
        contents.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        View next = new View(this) {
            private final InterfaceGraphic symbol = graphic(InterfaceGraphic.Shape.NEXT, MUTED, 16);
            @Override protected void onDraw(Canvas canvas) { symbol.draw(canvas); }
        };
        contents.addView(next, new LinearLayout.LayoutParams(dp(16), dp(16)));
        box.setContentDescription(item.optString("title") + ". " + item.optString("summary")
            + " " + item.optInt("minutes") + " minutos. Abrir módulo.");
    }

    private InterfaceGraphic.Shape moduleShape(String id) {
        return switch (id) {
            case "excel" -> InterfaceGraphic.Shape.TABLE;
            case "scripts" -> InterfaceGraphic.Shape.CODE;
            case "sap", "api" -> InterfaceGraphic.Shape.LINK;
            case "project", "projeto" -> InterfaceGraphic.Shape.CHECK;
            default -> InterfaceGraphic.Shape.BOOK;
        };
    }

    private void open(JSONObject item) {
        active = item;
        section = Math.min(store.position(item.optString("id")), item.optJSONArray("sections").length() - 1);
        settings.edit().putString("lastLesson", item.optString("id")).apply();
        go("lesson");
    }

    private void lesson() {
        JSONArray sections = active.optJSONArray("sections");
        JSONObject current = sections.optJSONObject(section);
        kicker(content, active.optString("category"), CLAY);
        headline(content, active.optString("title"), 35, INK);
        text(content, active.optString("summary"), 16, MUTED, false);
        LinearLayout card = panel(content, WHITE, LINE);
        kicker(card, "LEITURA " + (section + 1) + " DE " + sections.length(), MUTED);
        meter(card, section + 1, sections.length(), 0xFF39795D, SOFT, true);
        gap(card, 14);
        headline(card, current.optString("heading"), 30, INK);
        gap(card, 8);
        TextView paragraph = text(card, current.optString("body"), 17, INK, false);
        paragraph.setLineSpacing(dp(6), 1.08f);
        if (section < sections.length() - 1) {
            action(content, "Próximo trecho", () -> readSection(section + 1), INK, WHITE);
        } else {
            action(content, "Iniciar exercício", this::startQuiz, INK, WHITE);
        }
        if (section > 0) action(content, "Trecho anterior", () -> readSection(section - 1), WHITE, INK);
        if (section < sections.length() - 1) {
            action(content, "Ir para o exercício", this::startQuiz, WHITE, INK);
        }

        String labId = active.optString("id");
        if (labId.equals("api") || labId.equals("scripts") || labId.equals("sap")) {
            action(content, "Abrir simulação", () -> {
                simulatedPages = 0;
                simulatedRows = 0;
                simulatedRuns = 0;
                sapFirst = false;
                sapSecond = false;
                sapDeduplicate = false;
                go("lab");
            }, SOFT, INK);
        }
        if (PracticeKit.forLesson(labId) != null) {
            action(content, "Praticar no Excel", () ->
                startActivity(PracticeActivity.intentFor(this, labId)), SOFT, INK);
        }
        JSONArray links = active.optJSONArray("related");
        if (links != null && links.length() > 0) {
            gap(content, 20);
            headline(content, "Assuntos relacionados", 24, INK);
            for (int i = 0; i < links.length(); i++) {
                JSONObject related = store.find(links.optString(i));
                if (related == null) continue;
                String relation = related.optString("summary");
                text(content, relation, 14, MUTED, false);
                action(content, related.optString("title"), () -> open(related), SOFT, INK);
                gap(content, 8);
            }
        }
    }

    private void readSection(int next) {
        try {
            store.savePosition(active.optString("id"), next);
            section = next;
            render();
        } catch (Exception error) {
            report("reading", error);
        }
    }

    private void lab() {
        if (active.optString("id").equals("sap")) {
            sapLab();
            return;
        }
        boolean api = active.optString("id").equals("api");
        kicker(content, "SIMULAÇÃO OFFLINE", CLAY);
        headline(content, api ? "A página que falta" : "Processar o mesmo lote", 35, INK);
        text(content, api ? "Uma API de pedidos responde em duas páginas. Colete os registros e confira o total."
            : "A entrada tem três pedidos distintos. Rode o mesmo lote mais de uma vez e compare as duas regras.",
            16, MUTED, false);
        LinearLayout result = panel(content, INK, 0);
        kicker(result, api ? "PEDIDOS COLETADOS" : "LINHAS NA SAÍDA", 0xFFF4B28D);
        int count = api ? Integer.bitCount(simulatedPages) * 2 : simulatedRows;
        headline(result, Integer.toString(count), 41, WHITE);
        if (api) {
            String resultText = simulatedPages == 0 ? "Nenhuma página consultada."
                : simulatedPages == 1 ? "Página 1 recebida. Cursor da próxima página: p2."
                : "Fim da paginação. Os quatro pedidos foram coletados.";
            text(result, resultText, 15, WHITE, false);
            action(content, "Consultar a primeira página", () -> {
                simulatedPages |= 1;
                render();
            }, WHITE, INK);
            if ((simulatedPages & 1) != 0) {
                action(content, "Seguir o cursor p2", () -> {
                    simulatedPages |= 2;
                    render();
                }, SOFT, INK);
            }
            if (simulatedPages > 0) {
                var data = panel(content, WHITE, LINE);
                text(data, "IDs na coleta", 15, INK, true);
                text(data, simulatedPages == 1 ? "PED-101   PED-102"
                    : "PED-101   PED-102   PED-103   PED-104", 15, MUTED, false);
            }
        } else {
            text(result, "Execuções: " + simulatedRuns + " · pedidos distintos esperados: 3", 15, WHITE, false);
            action(content, "Acrescentar as três linhas", () -> {
                simulatedRows += 3;
                simulatedRuns++;
                render();
            }, WHITE, INK);
            action(content, "Reconstruir a saída pelas chaves", () -> {
                simulatedRows = 3;
                simulatedRuns++;
                render();
            }, SOFT, INK);
            if (simulatedRows > 3) {
                var data = panel(content, PEACH, 0);
                text(data, "A repetição gerou " + (simulatedRows - 3)
                    + " linhas duplicadas. Reconstrua o resultado para corrigir.", 15, INK, false);
            }
        }
        action(content, "Iniciar exercício", this::startQuiz, INK, WHITE);
    }

    private void sapLab() {
        kicker(content, "SIMULAÇÃO OFFLINE", CLAY);
        headline(content, "Conferir exportações do SAP", 35, INK);
        text(content, "Duas extrações se sobrepõem. Neste relatório há uma linha por pedido. "
            + "Importe os lotes e compare a planilha com o total de referência do SAP.", 16, MUTED, false);

        LinearLayout files = panel(content, WHITE, LINE);
        text(files, "Arquivos fictícios", 17, INK, true);
        sapSource(files, "Exportação A", SapReconciliation.FIRST, sapFirst, () -> {
            sapFirst = !sapFirst;
            render();
        });
        sapSource(files, "Exportação B", SapReconciliation.SECOND, sapSecond, () -> {
            sapSecond = !sapSecond;
            render();
        });

        SapReconciliation.Result result = SapReconciliation.reconcile(sapFirst, sapSecond, sapDeduplicate);
        LinearLayout summary = panel(content, INK, 0);
        kicker(summary, "CONFERÊNCIA DE TOTAIS", 0xFFF4B28D);
        headline(summary, result.rows() + " pedidos · " + reais(result.total()), 26, WHITE);
        text(summary, "Referência SAP: " + SapReconciliation.SOURCE_COUNT + " pedidos · "
            + reais(SapReconciliation.SOURCE_TOTAL), 15, 0xFFD9E6DB, false);
        if (sapFirst && sapSecond) {
            String verdict = sapDeduplicate
                ? "Conferência concluída. Os pedidos e o total correspondem ao relatório."
                : "Divergência de " + reais(result.total() - SapReconciliation.SOURCE_TOTAL)
                    + ". O pedido 000124 aparece nos dois lotes.";
            text(summary, verdict, 15, WHITE, false);
            action(content, sapDeduplicate ? "Conferir sem deduplicação" : "Remover repetição pela chave",
                () -> {
                    sapDeduplicate = !sapDeduplicate;
                    render();
                }, SOFT, INK);
        }
        action(content, "Iniciar exercício", this::startQuiz, INK, WHITE);
    }

    private void sapSource(LinearLayout target, String name, List<SapReconciliation.Order> orders,
                           boolean included, Runnable toggle) {
        gap(target, 8);
        text(target, name, 15, INK, true);
        for (SapReconciliation.Order order : orders) {
            text(target, order.id() + "     " + reais(order.amount()), 14, MUTED, false);
        }
        action(target, (included ? "Remover " : "Importar ") + name, toggle, included ? SOFT : WHITE, INK);
    }

    private static String reais(int amount) {
        return java.text.NumberFormat.getCurrencyInstance(new java.util.Locale("pt", "BR")).format(amount)
            .replace(' ', ' ');
    }

    private void startQuiz() {
        question = 0;
        chosen = -1;
        score = 0;
        answers = new JSONArray();
        attemptedSave = false;
        go("quiz");
    }

    private void quiz() {
        JSONArray questions = active.optJSONArray("questions");
        kicker(content, "EXERCÍCIO", CLAY);
        headline(content, active.optString("title"), 31, INK);
        if (question == questions.length()) {
            LinearLayout box = panel(content, SOFT, 0);
            headline(box, score + " de " + questions.length() + " acertos", 30, INK);
            text(box, score == questions.length()
                ? "Você demonstrou os conceitos deste exercício. Pratique em outro contexto para reunir mais evidências."
                : "Revise a explicação das questões e tente novamente com foco nos pontos em que teve dificuldade.",
                16, INK, false);
            if (!attemptedSave) action(box, "Salvar tentativa", this::saveQuiz, INK, WHITE);
            action(content, score < questions.length() ? "Ver o que revisar" : "Ver meu progresso",
                () -> go("progress"), INK, WHITE);
            action(content, "Voltar ao módulo", () -> go("lesson"), WHITE, INK);
            return;
        }
        JSONObject item = questions.optJSONObject(question);
        LinearLayout box = panel(content, WHITE, LINE);
        kicker(box, "QUESTÃO " + (question + 1) + " DE " + questions.length(), MUTED);
        meter(box, question + (chosen < 0 ? 0 : 1), questions.length(), 0xFF39795D, SOFT, false);
        gap(box, 12);
        text(box, item.optString("prompt"), 19, INK, true);
        JSONArray options = item.optJSONArray("options");
        int correct = item.optInt("answer");
        for (int i = 0; i < options.length(); i++) {
            int choice = i;
            int fill = chosen < 0 ? WHITE : i == correct ? SOFT : i == chosen ? PEACH : WHITE;
            action(box, options.optString(i), () -> {
                if (chosen >= 0) return;
                chosen = choice;
                answers.put(choice);
                if (choice == correct) score++;
                render();
            }, fill, INK).setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        }
        if (chosen >= 0) {
            LinearLayout feedback = panel(content, chosen == correct ? SOFT : PEACH, 0);
            text(feedback, chosen == correct ? "Resposta correta" : "Confira a resposta", 16, INK, true);
            text(feedback, item.optString("explanation"), 16, INK, false);
            action(content, question + 1 == questions.length() ? "Concluir exercício" : "Próxima questão",
                () -> {
                    question++;
                    chosen = -1;
                    if (question == questions.length()) saveQuiz();
                    else render();
                }, INK, WHITE);
        }
    }

    private void saveQuiz() {
        if (attemptedSave) return;
        try {
            store.record(active, score, answers);
            attemptedSave = true;
            diagnostics.event("study", "attempt_saved");
            render();
        } catch (Exception error) {
            render();
            report("study", error);
        }
    }

    private void tools() {
        headline(content, "Configurações", 35, INK);
        if (!status.isEmpty()) {
            LinearLayout notice = panel(content, SOFT, 0);
            text(notice, status, 15, INK, true).setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        }
        boolean healthy = store != null && !store.recovery;
        LinearLayout storage = panel(content, WHITE, LINE);
        headline(storage, "Diagnóstico", 23, INK);
        text(storage, healthy ? "Biblioteca local disponível."
            : "O arquivo de estudo não pôde ser carregado. Os dados originais foram preservados.",
            15, MUTED, false);
        text(storage, "O ZIP reúne a versão do app e eventos técnicos. Não inclui materiais, perguntas, contas ou credenciais.",
            14, MUTED, false);
        action(storage, "Exportar relatório técnico", () -> run("diagnostics", "Gerando relatório…",
            () -> diagnostics.export(!healthy, store == null ? 0 : store.lessons().size(),
                store == null ? 0 : store.attempts().size()),
            file -> share(file, "application/zip")), SOFT, INK);
        if (!healthy) {
            if (store != null && store.hasPrevious()) {
                action(storage, "Recuperar cópia local anterior", () -> new AlertDialog.Builder(this)
                    .setTitle("Restaurar cópia anterior?")
                    .setMessage("O LearnUp validará a cópia e guardará o arquivo atual antes da troca. Alterações feitas depois da cópia podem precisar ser recuperadas por sincronização.")
                    .setNegativeButton("Cancelar", null)
                    .setPositiveButton("Restaurar", (dialog, which) -> run("recovery", "Validando a cópia…",
                        () -> {
                            store.restorePrevious();
                            return true;
                        }, restored -> {
                            status = "Cópia local recuperada.";
                            render();
                        })).show(), WHITE, INK);
            }
        }

        if (healthy && BuildConfig.GOOGLE_ENABLED) googleSettings();

        LinearLayout update = panel(content, WHITE, LINE);
        headline(update, "Atualizações", 23, INK);
        text(update, "LearnUp " + BuildConfig.VERSION_NAME, 15, MUTED, false);
        boolean beta = settings.getBoolean("experimental", true);
        action(update, beta ? "Canal beta ativado" : "Somente versões estáveis", () -> {
            settings.edit().putBoolean("experimental", !beta).apply();
            render();
        }, SOFT, INK);
        if (BuildConfig.RELEASE_REPO.isEmpty()) {
            text(update, "A origem das versões será configurada na distribuição oficial.", 14, MUTED, false);
        } else {
            action(update, "Verificar atualizações", () -> run("update", "Consultando versões…",
                () -> Releases.check(beta), this::presentUpdate), SOFT, INK);
        }
    }

    private void googleSettings() {
        LinearLayout sync = panel(content, WHITE, LINE);
        headline(sync, "Sincronização", 23, INK);
        String last = settings.getString("lastSync", "");
        text(sync, last.isEmpty() ? "Use a pasta privada do LearnUp no seu Google Drive para transferir módulos e progresso."
            : "Última sincronização: " + last, 15, MUTED, false);
        action(sync, "Sincronizar com Google Drive", this::syncConsent, SOFT, INK);

        LinearLayout gemini = panel(content, WHITE, LINE);
        headline(gemini, "Gemini", 23, INK);
        text(gemini, "Gere um módulo a partir de um assunto usando um projeto Google seu.", 15, MUTED, false);
        action(gemini, "Criar módulo", this::generationDialog, SOFT, INK);
    }

    private void syncConsent() {
        new AlertDialog.Builder(this).setTitle("Sincronizar a biblioteca")
            .setMessage("O LearnUp enviará módulos pessoais, pontos de leitura e tentativas à pasta privada do aplicativo na conta que você autorizar. Nesta versão, o primeiro vínculo fica associado à biblioteca local.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Autorizar Google Drive", (dialog, which) -> authorize(DRIVE)).show();
    }

    private void generationDialog() {
        if (store == null || store.recovery || busy) return;
        LinearLayout form = column();
        form.setPadding(dp(20), 0, dp(20), 0);
        EditText subject = field(form, "Assunto do módulo", "");
        EditText projectId = field(form, "ID do projeto Google Cloud", settings.getString("googleProject", ""));
        EditText modelId = field(form, "Modelo Gemini", settings.getString("geminiModel", "gemini-2.5-flash"));
        text(form, "O assunto será enviado ao Google. Use temas gerais ou exemplos fictícios.",
            13, MUTED, false);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Criar módulo com Gemini")
            .setView(form).setNegativeButton("Cancelar", null)
            .setPositiveButton("Autorizar e gerar", null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String topic = subject.getText().toString().trim();
            String pid = projectId.getText().toString().trim();
            String mid = modelId.getText().toString().trim();
            if (topic.length() < 4 || topic.length() > 160) {
                subject.setError("Use de 4 a 160 caracteres");
                return;
            }
            if (!pid.matches("[a-z][a-z0-9-]{4,28}[a-z0-9]")) {
                projectId.setError("Digite um ID de projeto válido");
                return;
            }
            if (!mid.matches("gemini-[a-zA-Z0-9.-]{2,75}")) {
                modelId.setError("Digite um modelo Gemini válido");
                return;
            }
            generationSubject = topic;
            project = pid;
            model = mid;
            settings.edit().putString("googleProject", pid).putString("geminiModel", mid).apply();
            dialog.dismiss();
            go("tools");
            authorize(GEMINI);
        }));
        dialog.show();
    }

    private EditText field(LinearLayout layout, String hint, String value) {
        EditText field = new EditText(this);
        field.setTypeface(bodyFont);
        field.setHint(hint);
        field.setText(value);
        field.setTextSize(16);
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT);
        layout.addView(field, new LinearLayout.LayoutParams(-1, -2));
        return field;
    }

    private void authorize(int request) {
        if (busy) return;
        busy = true;
        List<Scope> scopes = request == DRIVE ? java.util.Collections.singletonList(new Scope(Network.DRIVE_SCOPE))
            : java.util.Arrays.asList(new Scope(Network.CLOUD_SCOPE), new Scope(Network.GEMINI_SCOPE));
        var options = AuthorizationRequest.builder().setRequestedScopes(scopes).build();
        Identity.getAuthorizationClient(this).authorize(options)
            .addOnSuccessListener(result -> {
                if (isFinishing() || isDestroyed()) return;
                if (result.hasResolution()) {
                    try {
                        startIntentSenderForResult(result.getPendingIntent().getIntentSender(),
                            request, null, 0, 0, 0);
                    } catch (IntentSender.SendIntentException error) {
                        busy = false;
                        report("authorization", error);
                    }
                } else {
                    busy = false;
                    connect(request, result.getAccessToken());
                }
            }).addOnFailureListener(error -> {
                busy = false;
                report("authorization", error);
            });
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == PROGRESS) {
            if (result == RESULT_OK && data != null) {
                String destination = ProgressActivity.destinationFrom(data);
                if ("library".equals(destination) || "tools".equals(destination)) {
                    go(destination);
                } else if (destination != null && destination.startsWith("lesson/") && store != null) {
                    JSONObject lesson = store.find(destination.substring("lesson/".length()));
                    if (lesson != null) open(lesson);
                }
            }
            return;
        }
        if (request == INSTALL) {
            File apk = pendingApk;
            pendingApk = null;
            if (apk != null && getPackageManager().canRequestPackageInstalls()) install(apk);
            return;
        }
        if (request != DRIVE && request != GEMINI) return;
        busy = false;
        if (result != RESULT_OK || data == null) {
            status = "Autorização cancelada.";
            render();
            return;
        }
        try {
            connect(request, Identity.getAuthorizationClient(this)
                .getAuthorizationResultFromIntent(data).getAccessToken());
        } catch (Exception error) {
            report("authorization", error);
        }
    }

    private void connect(int request, String token) {
        if (token == null || token.isEmpty()) {
            status = "O Google não retornou autorização.";
            render();
            return;
        }
        if (request == DRIVE) {
            run("sync", "Sincronizando biblioteca e progresso…", () -> {
                String permissionId = Network.account(token);
                String bound = settings.getString("driveAccount", null);
                if (bound != null && !bound.equals(permissionId)) throw new SecurityException("account changed");
                if (bound == null && !settings.edit().putString("driveAccount", permissionId).commit()) {
                    throw new java.io.IOException("account binding");
                }
                Network.sync(store, token);
                return java.text.DateFormat.getDateTimeInstance().format(new java.util.Date());
            }, date -> {
                settings.edit().putString("lastSync", date).apply();
                status = "Sincronização concluída.";
                render();
            });
        } else if (generationSubject != null) {
            String subject = generationSubject;
            generationSubject = null;
            String quotaProject = project;
            String selectedModel = model;
            run("gemini", "Gerando e revisando o módulo…", () -> {
                JSONObject lesson = Network.generate(subject, token, quotaProject, selectedModel);
                store.publish(lesson);
                return lesson;
            }, this::open);
        } else {
            status = "Retome a geração e informe novamente o assunto.";
            render();
        }
    }

    private <T> void run(String component, String working, Callable<T> task, Consumer<T> success) {
        if (busy) return;
        busy = true;
        status = working;
        render();
        diagnostics.event(component, "started");
        IO.execute(() -> {
            try {
                T result = task.call();
                diagnostics.event(component, "completed");
                runOnUiThread(() -> {
                    busy = false;
                    if (isFinishing() || isDestroyed()) return;
                    status = "";
                    success.accept(result);
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    busy = false;
                    if (!isFinishing() && !isDestroyed()) report(component, error);
                });
            }
        });
    }

    private void report(String component, Exception error) {
        String reason;
        if (error instanceof Network.RequestFailure failure) {
            diagnostics.event(component, "http_" + failure.code);
            if (component.equals("update")) {
                reason = switch (failure.code) {
                    case 404 -> "O canal GitHub ainda não está disponível. O estudo offline segue disponível.";
                    case 403, 429 -> "O GitHub limitou as consultas. Tente novamente mais tarde.";
                    default -> "O GitHub respondeu com erro HTTP " + failure.code + ".";
                };
            } else reason = switch (failure.code) {
                case 401, 403 -> "A autorização ou o projeto Google não permitiu a operação. Confira as permissões e a API.";
                case 429 -> "A cota do serviço foi atingida. Tente novamente mais tarde.";
                default -> "O serviço respondeu com erro HTTP " + failure.code + ".";
            };
        } else {
            diagnostics.event(component, error.getClass().getSimpleName());
            reason = switch (component) {
                case "gemini" -> "A geração ou a revisão falhou. Nenhum módulo foi publicado.";
                case "sync" -> error instanceof SecurityException
                    ? "Autorize a conta já vinculada a esta biblioteca."
                    : "A sincronização não terminou. Tente novamente com conexão.";
                case "reading", "study" -> "Não foi possível salvar. Verifique o armazenamento e tente novamente.";
                case "authorization" -> "Não foi possível autorizar no Google. Confira a configuração do aplicativo e os serviços do Google Play.";
                case "update" -> "Não foi possível verificar o pacote ou consultar as versões.";
                default -> "A operação não pôde ser concluída.";
            };
        }
        status = reason;
        if (screen.equals("tools")) render();
        else Toast.makeText(this, reason, Toast.LENGTH_LONG).show();
    }

    private void share(File file, String mime) {
        Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".files", file);
        Intent intent = new Intent(Intent.ACTION_SEND).setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        status = "Relatório preparado. Escolha onde salvar ou compartilhar.";
        render();
        startActivity(Intent.createChooser(intent, "Relatório do LearnUp"));
    }

    private void presentUpdate(Releases.Update update) {
        if (update == null) {
            status = "Nenhuma atualização compatível encontrada neste canal.";
            render();
            return;
        }
        new AlertDialog.Builder(this).setTitle("LearnUp " + update.version())
            .setMessage("Há uma versão compatível disponível. O Android pedirá confirmação para instalar.")
            .setNegativeButton("Mais tarde", null)
            .setPositiveButton("Baixar", (dialog, which) -> run("update", "Baixando e verificando o APK…",
                () -> Releases.download(this, update), this::install)).show();
    }

    private void install(File apk) {
        if (!getPackageManager().canRequestPackageInstalls()) {
            pendingApk = apk;
            startActivityForResult(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + getPackageName())), INSTALL);
            return;
        }
        Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".files", apk);
        Intent installer = new Intent(Intent.ACTION_VIEW).setDataAndType(uri,
            "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(installer);
        } catch (android.content.ActivityNotFoundException error) {
            report("update", error);
        }
    }

    @Override public void onBackPressed() {
        if (screen.equals("quiz") && !attemptedSave && answers.length() > 0) {
            new AlertDialog.Builder(this).setTitle("Sair do exercício?")
                .setMessage("As respostas desta tentativa ainda não foram salvas.")
                .setNegativeButton("Continuar", null)
                .setPositiveButton("Sair", (dialog, which) -> go("lesson")).show();
        } else if (screen.equals("quiz")) go("lesson");
        else if (screen.equals("lab")) go("lesson");
        else if (screen.equals("lesson")) go("library");
        else if (!screen.equals("home")) go("home");
        else super.onBackPressed();
    }
}
