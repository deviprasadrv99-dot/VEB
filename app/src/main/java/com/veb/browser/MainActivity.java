package com.veb.browser;

import android.app.*;
import android.content.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.*;
import android.view.inputmethod.*;
import android.webkit.*;
import android.widget.*;
import java.io.ByteArrayInputStream;
import java.util.*;

public class MainActivity extends Activity {
    static final String HOME = "https://veb.home/";
    static final int BG = 0xFF03050D, CARD = 0xFF10183A, CYAN = 0xFF36D9FF, VIOLET = 0xFF873CFF, SILVER = 0xFFC9D5F5;
    final List<WebView> tabs = new ArrayList<>();
    WebView web;
    EditText bar;
    ProgressBar progress;
    FrameLayout holder;
    LinearLayout strip;
    SharedPreferences cfg;
    ValueCallback<Uri[]> upload;
    Typeface bold;
    LinearLayout top, bottom;
    View full;
    WebChromeClient.CustomViewCallback fullDone;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        cfg = getSharedPreferences("settings", MODE_PRIVATE);
        bold = Typeface.create("sans-serif", Typeface.NORMAL);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);
        LinearLayout root = column();
        root.setBackgroundColor(BG);
        strip = new LinearLayout(this);
        strip.setPadding(16, 14, 16, 0);
        strip.setLayoutTransition(new android.animation.LayoutTransition());
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.addView(strip);
        root.addView(scroll);
        top = new LinearLayout(this);
        bar = new EditText(this);
        bar.setSingleLine();
        bar.setTypeface(bold);
        bar.setTextSize(15);
        root.setFocusableInTouchMode(true);
        bar.setOnFocusChangeListener((v, has) -> {
            if (web == null) return;
            if (has) { String u = web.getUrl(); bar.setText(u == null || u.startsWith(HOME) ? "" : u); bar.selectAll(); }
            else address(web.getUrl());
        });
        bar.setTextColor(SILVER);
        bar.setHintTextColor(0xFF7C87A6);
        GradientDrawable field = pill(0xFF070D26);
        field.setStroke(2, 0xFF354BFF);
        bar.setBackground(field);
        bar.setCompoundDrawablesWithIntrinsicBounds(android.R.drawable.ic_menu_search, 0, 0, 0);
        bar.setCompoundDrawablePadding(20);
        bar.setPadding(44, 20, 44, 20);
        top.setPadding(20, 14, 8, 14);
        top.setGravity(Gravity.CENTER_VERTICAL);
        bar.setSelectAllOnFocus(true);
        bar.setImeOptions(EditorInfo.IME_ACTION_GO);
        bar.setOnEditorActionListener((v, id, e) -> { go(bar.getText().toString()); return true; });
        top.addView(bar, new LinearLayout.LayoutParams(0, -2, 1));
        button(top, "⋮", this::showMenu);
        root.addView(top);
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(CYAN));
        root.addView(progress, new LinearLayout.LayoutParams(-1, 8));
        holder = new FrameLayout(this);
        root.addView(holder, new LinearLayout.LayoutParams(-1, 0, 1));
        bottom = new LinearLayout(this);
        String[] icons = {"◀", "▶", "⌂", "⟳", "＋"};
        for (int i = 0; i < icons.length; i++) {
            final int n = i;
            Button b = button(bottom, icons[i], v -> {
                if (n == 0 && web.canGoBack()) web.goBack();
                if (n == 1 && web.canGoForward()) web.goForward();
                if (n == 2) web.loadUrl(HOME);
                if (n == 3) web.reload();
                if (n == 4) newTab(HOME);
            });
            b.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        }
        View line = new View(this);
        line.setBackgroundColor(0xFF2F5BE0);
        root.addView(line, new LinearLayout.LayoutParams(-1, 2));
        root.addView(bottom);
        setContentView(root);
        Uri link = getIntent().getData();
        newTab(link != null ? link.toString() : HOME);
        if (state == null && link == null) intro();
        loadAds();
    }

    void intro() {
        if (android.provider.Settings.Global.getFloat(getContentResolver(), android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f) return;
        final Intro view = new Intro(this);
        ((ViewGroup) getWindow().getDecorView()).addView(view, new ViewGroup.LayoutParams(-1, -1));
        android.animation.ValueAnimator run = android.animation.ValueAnimator.ofFloat(0f, 5.2f);
        run.setDuration(5200);
        run.setInterpolator(new android.view.animation.LinearInterpolator());
        run.addUpdateListener(a -> {
            view.time = (Float) a.getAnimatedValue();
            view.setAlpha(Math.min(1f, (5.2f - view.time) / 0.5f));
            view.invalidate();
            if (view.time >= 5.2f) ((ViewGroup) getWindow().getDecorView()).removeView(view);
        });
        view.setOnClickListener(v -> run.end());
        view.postDelayed(run::start, 900);
    }

    class Intro extends View {
        float time;
        final android.graphics.Paint paint = new android.graphics.Paint(3);
        final android.graphics.Bitmap logo = android.graphics.BitmapFactory.decodeResource(getResources(), R.drawable.logo);

        android.graphics.Bitmap onlyV;

        android.graphics.Bitmap withoutRing() {
            int w = logo.getWidth(), h = logo.getHeight();
            float k = w / 1010f;
            android.graphics.Path line = new android.graphics.Path();
            for (int i = 0; i < RING.length; i += 2) {
                float x = (RING[i] - 140) * k, y = (RING[i + 1] - 245) * k;
                if (i == 0) line.moveTo(x, y); else line.lineTo(x, y);
            }
            android.graphics.Bitmap mask = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas c = new android.graphics.Canvas(mask);
            android.graphics.Paint brush = new android.graphics.Paint(1);
            brush.setStyle(android.graphics.Paint.Style.STROKE);
            brush.setStrokeWidth(74 * k);
            brush.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            c.drawPath(line, brush);
            brush.setStyle(android.graphics.Paint.Style.FILL);
            c.drawOval(695 * k, 68 * k, 975 * k, 94 * k, brush);
            c.drawOval(820 * k, 0, 848 * k, 142 * k, brush);
            c.drawCircle(834 * k, 81 * k, 36 * k, brush);
            int[] pixels = new int[w * h], cover = new int[w * h];
            logo.getPixels(pixels, 0, w, 0, 0, w, h);
            mask.getPixels(cover, 0, w, 0, 0, w, h);
            for (int x = 0; x < w; x++) {
                for (int y = 0; y < h; y++) {
                    if ((cover[y * w + x] >>> 24) == 0) continue;
                    int end = y;
                    while (end < h && (cover[end * w + x] >>> 24) != 0) end++;
                    int above = y > 0 ? pixels[(y - 1) * w + x] : 0, below = end < h ? pixels[end * w + x] : 0;
                    for (int j = y; j < end; j++) {
                        float t = (j - y + 1f) / (end - y + 1f);
                        int color = 0;
                        for (int shift = 0; shift < 32; shift += 8)
                            color |= (int) (((above >>> shift) & 255) * (1 - t) + ((below >>> shift) & 255) * t) << shift;
                        pixels[j * w + x] = color;
                    }
                    y = end;
                }
            }
            return android.graphics.Bitmap.createBitmap(pixels, w, h, android.graphics.Bitmap.Config.ARGB_8888);
        }

        Intro(Context context) {
            super(context);
            onlyV = withoutRing();
        }

        float ease(float from, float length) {
            float p = Math.max(0, Math.min(1, (time - from) / length));
            return p * p * p * (p * (p * 6 - 15) + 10);
        }

        final float[] RING = {368,553, 330,575, 270,625, 220,680, 198,715, 205,740, 235,753, 300,752, 380,735, 470,705, 580,668, 700,620, 820,567, 930,508, 1020,452, 1090,408, 1125,375, 1130,350, 1112,332, 1080,323, 1040,322, 990,323};

        @Override protected void onDraw(android.graphics.Canvas c) {
            float w = getWidth(), h = getHeight(), size = Math.min(w, h) * 0.78f;
            c.drawColor(0xFF01030C);
            float height = size * logo.getHeight() / logo.getWidth();
            float left = (w - size) / 2, top = h * 0.45f - height / 2, k = size / 1010f;
            android.graphics.RectF box = new android.graphics.RectF(left, top, left + size, top + height);

            android.graphics.Path line = new android.graphics.Path();
            for (int i = 0; i < RING.length; i += 2) {
                float x = left + (RING[i] - 140) * k, y = top + (RING[i + 1] - 245) * k;
                if (i == 0) line.moveTo(x, y); else line.lineTo(x, y);
            }
            android.graphics.Paint brush = new android.graphics.Paint(1);
            brush.setStyle(android.graphics.Paint.Style.STROKE);
            brush.setStrokeWidth(56 * k);
            brush.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            brush.setStrokeJoin(android.graphics.Paint.Join.ROUND);
            android.graphics.Path band = new android.graphics.Path();
            brush.getFillPath(line, band);
            float starX = left + size * 0.826f, starY = top + height * 0.107f;

            float v = ease(0.2f, 1.3f);
            c.save();
            c.clipRect(left, top, left + size, top + height * 0.8f);
            c.scale(0.92f + 0.08f * v, 0.92f + 0.08f * v, w / 2, top + height * 0.4f);
            paint.setAlpha((int) (255 * v));
            if (onlyV == null) onlyV = withoutRing();
            c.drawBitmap(onlyV, null, box, paint);
            c.restore();

            float turn = ease(1.2f, 2.3f);
            android.graphics.PathMeasure measure = new android.graphics.PathMeasure(line, false);
            if (turn > 0) {
                android.graphics.Path done = new android.graphics.Path(), shown = new android.graphics.Path();
                measure.getSegment(0, measure.getLength() * turn, done, true);
                brush.getFillPath(done, shown);
                c.save();
                c.clipPath(shown);
                paint.setAlpha(255);
                c.drawBitmap(logo, null, box, paint);
                c.restore();
            }
            if (turn > 0 && turn < 1) {
                float[] at = new float[2];
                measure.getPosTan(measure.getLength() * turn, at, null);
                glow(c, at[0], at[1], size * 0.13f);
            }

            float words = ease(3.2f, 0.9f);
            c.save();
            c.clipRect(left, top + height * 0.8f, left + size * words, top + height);
            c.translate(0, (1 - words) * height * 0.04f);
            paint.setAlpha((int) (255 * words));
            c.drawBitmap(logo, null, box, paint);
            c.restore();

            paint.setAlpha((int) (255 * ease(4.0f, 0.5f)));
            c.drawBitmap(logo, null, box, paint);
            float spark = (float) Math.sin(Math.PI * ease(3.4f, 0.9f));
            if (spark > 0.01f) glow(c, starX, starY, size * 0.12f * spark);

            paint.setTextAlign(android.graphics.Paint.Align.CENTER);
            paint.setTextSize(size * 0.045f);
            paint.setLetterSpacing(0.35f);
            paint.setColor(0xFFC9D5F5);
            paint.setAlpha((int) (255 * ease(4.0f, 0.5f)));
            c.drawText("BEYOND THE WEB.", w / 2, top + height + size * 0.09f, paint);
        }

        void glow(android.graphics.Canvas c, float x, float y, float radius) {
            android.graphics.Paint light = new android.graphics.Paint(1);
            light.setShader(new android.graphics.RadialGradient(x, y, radius, 0xFFF3F6FF, 0x00176BFF, android.graphics.Shader.TileMode.CLAMP));
            c.drawCircle(x, y, radius, light);
        }
    }

    LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    GradientDrawable pill(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(100);
        return d;
    }

    Button button(LinearLayout row, String text, View.OnClickListener click) {
        Button b = new Button(this, null, android.R.attr.borderlessButtonStyle);
        b.setText(text);
        b.setTypeface(bold);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTextColor(SILVER);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setOnClickListener(click);
        row.addView(b);
        return b;
    }

    void go(String input) {
        String s = input.trim();
        if (s.isEmpty()) return;
        String url;
        if (s.startsWith("http://") || s.startsWith("https://")) url = s;
        else if (!s.contains(" ") && Patterns.WEB_URL.matcher(s).matches()) url = "https://" + s;
        else url = engine() + "?q=" + Uri.encode(s);
        web.loadUrl(url);
        bar.clearFocus();
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(bar.getWindowToken(), 0);
    }

    void address(String u) {
        bar.setHint(cfg.getBoolean("private", false) ? "Private: history off" : "Search or type URL");
        if (!bar.hasFocus()) bar.setText(u == null || u.startsWith(HOME) ? "" : String.valueOf(Uri.parse(u).getHost()).replaceFirst("^(www|m)\\.", ""));
    }

    void newTab(String url) {
        WebView w = new WebView(this);
        w.setBackgroundColor(BG);
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setGeolocationEnabled(false);
        s.setSafeBrowsingEnabled(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        apply(w);
        w.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                String u = r.getUrl().toString();
                if (r.isForMainFrame() && u.startsWith(HOME + "news")) return new WebResourceResponse("text/html", "utf-8", new ByteArrayInputStream(news(r.getUrl()).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
                if (!r.isForMainFrame() && cfg.getBoolean("ads", true) && isAd(r.getUrl().getHost())) return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
                if (cfg.getBoolean("ads", true) && !r.isForMainFrame() && String.valueOf(r.getUrl().getHost()).matches("(.*\\.)?(popads|popcash|propellerads|adsterra|onclickads|exoclick|juicyads|trafficjunky|taboola|outbrain|mgid|adnxs|criteo|doubleclick|googlesyndication)\\.(com|net)"))
                    return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
                if (u.equals(HOME + "wall.jpg")) return new WebResourceResponse("image/jpeg", null, getResources().openRawResource(R.drawable.wall));
                if (u.equals(HOME + "icon.png")) return new WebResourceResponse("image/png", null, getResources().openRawResource(R.drawable.icon));
                if (u.equals(HOME)) return new WebResourceResponse("text/html", "utf-8", new ByteArrayInputStream(page().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
                if (u.equals(HOME + "logo.png")) return new WebResourceResponse("image/png", null, getResources().openRawResource(R.drawable.logo));
                return null;
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String link = r.getUrl().toString();
                if (link.startsWith(HOME)) {
                    if (link.equals(HOME) || link.startsWith(HOME + "news")) return false;
                    if (!HOME.equals(v.getUrl())) return true;
                    if (link.equals(HOME + "m/new")) newTab(HOME);
                    else if (link.equals(HOME + "m/bookmarks")) pick("Bookmarks", getSharedPreferences("bookmarks", MODE_PRIVATE));
                    else if (link.equals(HOME + "m/history")) showHistory();
                    else if (link.equals(HOME + "m/downloads")) startActivity(new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS));
                    else if (link.equals(HOME + "m/settings")) showSettings();
                    else if (link.equals(HOME + "add")) addSite();
                    else if (link.equals(HOME + "remove")) removeSite();
                    else if (link.equals(HOME + "city")) askCity();
                    else if (link.startsWith(HOME + "share")) share(r.getUrl().getQueryParameter("q"));
                    return true;
                }
                String scheme = r.getUrl().getScheme();
                if ("http".equals(scheme) || "https".equals(scheme)) return cfg.getBoolean("ads", true) && isAd(r.getUrl().getHost());
                if ("tel".equals(scheme) || "mailto".equals(scheme) || "upi".equals(scheme)) {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl())); }
                    catch (ActivityNotFoundException e) { toast("No app can open this link"); }
                }
                return true;
            }
            @Override public void doUpdateVisitedHistory(WebView v, String u, boolean reload) {
                if (v == web) address(u);
                clean(v, u);
            }
            @Override public void onPageFinished(WebView v, String u) {
                drawTabs();
                clean(v, u);
                if (cfg.getBoolean("private", false) || u == null || !u.startsWith("http") || u.startsWith(HOME)) return;
                String old = cfg.getString("visits", "");
                if (old.startsWith(u + "\t")) return;
                String[] rows = (u + "\t" + String.valueOf(v.getTitle()).replaceAll("[\t\n]", " ") + "\n" + old).split("\n");
                cfg.edit().putString("visits", TextUtils.join("\n", Arrays.copyOf(rows, Math.min(rows.length, 200))) + "\n").apply();
            }
        });
        w.setWebChromeClient(new WebChromeClient() {
            @Override public void onShowCustomView(View view, CustomViewCallback done) {
                if (full != null) { done.onCustomViewHidden(); return; }
                full = view;
                fullDone = done;
                view.setBackgroundColor(0xFF000000);
                ((ViewGroup) getWindow().getDecorView()).addView(view, new ViewGroup.LayoutParams(-1, -1));
                getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
                setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
            }
            @Override public void onHideCustomView() { exitFull(); }
            @Override public void onProgressChanged(WebView v, int p) {
                if (v != web) return;
                progress.setProgress(p);
                clean(v, v.getUrl());
                progress.setVisibility(p < 100 ? View.VISIBLE : View.INVISIBLE);
            }
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (upload != null) upload.onReceiveValue(null);
                upload = cb;
                try { startActivityForResult(p.createIntent(), 1); }
                catch (ActivityNotFoundException e) { upload = null; return false; }
                return true;
            }
        });
        w.setDownloadListener((u, agent, disposition, mime, length) -> {
            if (!u.startsWith("http")) { toast("This download type isn't supported"); return; }
            String name = URLUtil.guessFileName(u, disposition, mime);
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(u));
            String cookie = CookieManager.getInstance().getCookie(u);
            if (cookie != null) r.addRequestHeader("Cookie", cookie);
            r.addRequestHeader("User-Agent", agent);
            r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
            ((DownloadManager) getSystemService(DOWNLOAD_SERVICE)).enqueue(r);
            toast("Downloading " + name);
        });
        tabs.add(w);
        show(w);
        w.loadUrl(url);
    }

    void show(WebView w) {
        web = w;
        holder.removeAllViews();
        holder.addView(w);
        for (WebView other : tabs) if (other != w) other.onPause();
        w.onResume();
        bar.clearFocus();
        address(w.getUrl());
        progress.setVisibility(View.INVISIBLE);
        drawTabs();
    }

    void clean(WebView v, String u) {
        if (!cfg.getBoolean("ads", true) || u == null || !u.startsWith("http") || u.startsWith(HOME)) return;
        v.evaluateJavascript("(function(){window.open=function(){return null};if(document.getElementById('veb-clean'))return;var c=document.createElement('style');c.id='veb-clean';c.textContent='ins.adsbygoogle,[id^=google_ads],[id^=div-gpt-ad],iframe[src*=doubleclick],iframe[src*=googlesyndication],.ad-banner,.advertisement,.ad-container,.ad-slot,.adsbox,[data-ad-slot]{display:none!important}';(document.head||document.documentElement).appendChild(c)})()", null);
    }

    void drawTabs() {
        strip.removeAllViews();
        for (final WebView t : tabs) {
            String title = t.getTitle();
            if (title == null || title.isEmpty()) title = "New tab";
            if (title.length() > 16) title = title.substring(0, 16) + "…";
            LinearLayout chip = new LinearLayout(this);
            GradientDrawable look = pill(t == web ? 0xFF0B1A4A : 0xFF070D26);
            look.setStroke(2, t == web ? 0xFF4A6BFF : 0xFF26336E);
            look.setCornerRadius(100);
            chip.setBackground(look);
            int color = 0xFFF3F6FF;
            text(chip, title, color, 36).setOnClickListener(v -> show(t));
            text(chip, "✕", color, 28).setOnClickListener(v -> close(t));
            LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(-2, -2);
            gap.setMarginEnd(14);
            strip.addView(chip, gap);
        }
        text(strip, "＋", 0xFFEEF1FA, 36).setOnClickListener(v -> newTab(HOME));
    }

    TextView text(LinearLayout row, String value, int color, int side) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextColor(color);
        t.setTextSize(13);
        t.setPadding(side, 18, side, 18);
        row.addView(t);
        return t;
    }

    void close(WebView t) {
        int i = tabs.indexOf(t);
        if (i < 0) return;
        tabs.remove(i);
        if (t == web) holder.removeAllViews();
        t.destroy();
        if (tabs.isEmpty()) newTab(HOME);
        else if (t == web) show(tabs.get(Math.max(0, i - 1)));
        else drawTabs();
    }

    String engine() {
        String[] all = {"https://www.google.com/search", "https://www.bing.com/search", "https://duckduckgo.com/"};
        return all[cfg.getInt("engine", 0)];
    }

    void apply(WebView w) {
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(cfg.getBoolean("js", true));
        s.setLoadsImagesAutomatically(cfg.getBoolean("images", true));
        s.setSupportZoom(cfg.getBoolean("zoom", false));
        s.setBuiltInZoomControls(cfg.getBoolean("zoom", false));
        s.setTextZoom(cfg.getInt("text", 100));
        s.setSafeBrowsingEnabled(cfg.getBoolean("safe", true));
        s.setUserAgentString(cfg.getBoolean("desktop", false)
            ? WebSettings.getDefaultUserAgent(this).replaceFirst("Linux; Android[^)]*", "X11; Linux x86_64").replace("Mobile ", "") : null);
        CookieManager.getInstance().setAcceptCookie(cfg.getBoolean("cookies", true));
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, cfg.getBoolean("third", false));
    }

    void find() {
        final EditText word = new EditText(this);
        new AlertDialog.Builder(this).setTitle("Find in page").setView(word)
            .setPositiveButton("Find", (d, i) -> web.findAllAsync(word.getText().toString()))
            .setNegativeButton("Clear", (d, i) -> web.clearMatches()).show();
    }

    void showMenu(View anchor) {
        PopupMenu m = new PopupMenu(this, anchor);
        for (String item : new String[]{"Add bookmark", "Bookmarks", "History", "Downloads", "Desktop site", "Share page", "Find in page", "Settings"}) m.getMenu().add(item);
        m.setOnMenuItemClickListener(item -> {
            String c = item.getTitle().toString();
            SharedPreferences marks = getSharedPreferences("bookmarks", MODE_PRIVATE);
            if (c.equals("Settings")) showSettings();
            else if (c.equals("Find in page")) find();
            else if (c.equals("History")) showHistory();
            else if (c.equals("Downloads")) startActivity(new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS));
            else if (c.equals("Share page")) share(web.getUrl());
            else if (c.equals("Desktop site")) {
                WebSettings s = web.getSettings();
                String ua = s.getUserAgentString();
                s.setUserAgentString(ua.contains("X11") ? null : ua.replaceFirst("Linux; Android[^)]*", "X11; Linux x86_64").replace("Mobile ", ""));
                web.reload();
            } else if (c.equals("Add bookmark")) {
                if (web.getUrl() != null) marks.edit().putString(web.getUrl(), String.valueOf(web.getTitle())).apply();
                toast("Bookmarked");
            } else pick("Bookmarks", marks);
            return true;
        });
        m.show();
    }

    void pick(String title, SharedPreferences saved) {
        final List<String> urls = new ArrayList<>(saved.getAll().keySet());
        String[] names = new String[urls.size()];
        for (int i = 0; i < names.length; i++) names[i] = saved.getString(urls.get(i), urls.get(i));
        new AlertDialog.Builder(this).setTitle(title).setItems(names, (d, i) -> web.loadUrl(urls.get(i))).show();
    }

    void showHistory() {
        final String[] rows = cfg.getString("visits", "").split("\n");
        if (rows[0].isEmpty()) { toast("No history yet"); return; }
        String[] names = new String[rows.length];
        for (int i = 0; i < rows.length; i++) {
            String[] part = rows[i].split("\t");
            names[i] = part.length > 1 ? part[1] : part[0];
        }
        new AlertDialog.Builder(this).setTitle("History")
            .setItems(names, (d, i) -> web.loadUrl(rows[i].split("\t")[0]))
            .setNegativeButton("Clear", (d, i) -> cfg.edit().remove("visits").apply()).show();
    }

    TextView label(LinearLayout box, TextView t, String text) {
        t.setText(text);
        t.setTypeface(bold);
        t.setTextSize(18);
        t.setTextColor(SILVER);
        t.setPadding(48, 28, 48, 28);
        box.addView(t);
        return t;
    }

    void toggle(LinearLayout box, String key, boolean fallback, String name) {
        Switch t = new Switch(this);
        label(box, t, name);
        t.setChecked(cfg.getBoolean(key, fallback));
        t.setOnCheckedChangeListener((v, on) -> {
            cfg.edit().putBoolean(key, on).apply();
            for (WebView w : tabs) apply(w);
            address(web.getUrl());
        });
    }

    void choose(LinearLayout box, String key, String title, String[] names, int[] values, int fallback) {
        label(box, new TextView(this), title).setOnClickListener(v ->
            new AlertDialog.Builder(this).setTitle(title).setItems(names, (d, i) -> {
                cfg.edit().putInt(key, values[i]).apply();
                for (WebView w : tabs) apply(w);
                web.reload();
            }).show());
    }

    void showSettings() {
        LinearLayout box = column();
        box.setBackgroundColor(BG);
        label(box, new TextView(this), "SETTINGS").setTextColor(CYAN);
        choose(box, "engine", "Search engine", new String[]{"Google", "Bing", "DuckDuckGo"}, new int[]{0, 1, 2}, 0);
        choose(box, "text", "Text size", new String[]{"Small", "Normal", "Large", "Huge"}, new int[]{85, 100, 120, 145}, 100);
        toggle(box, "private", false, "Private (no history)");
        label(box, new TextView(this), "About VEB").setOnClickListener(v -> {
            ImageView mark = new ImageView(this);
            mark.setImageResource(R.drawable.logo);
            mark.setAdjustViewBounds(true);
            mark.setMaxHeight(500);
            new AlertDialog.Builder(this).setView(mark).setMessage("VEB 1.0\nBEYOND THE WEB.").show();
        });
        toggle(box, "ads", true, "Block website ads");
        label(box, new TextView(this), "Time zone").setOnClickListener(v -> {
            String[] zones = {"Asia/Kolkata", "Asia/Dubai", "Europe/London", "America/New_York", "America/Los_Angeles", "Asia/Tokyo", "Australia/Sydney", "UTC"};
            new AlertDialog.Builder(this).setTitle("Time zone").setItems(zones, (d, i) -> { cfg.edit().putString("zone", zones[i]).apply(); web.reload(); }).show();
        });
        toggle(box, "desktop", false, "Desktop site");
        toggle(box, "zoom", false, "Pinch to zoom");
        toggle(box, "js", true, "JavaScript");
        toggle(box, "images", true, "Load images");
        toggle(box, "cookies", true, "Allow cookies");
        toggle(box, "third", false, "Third-party cookies");
        toggle(box, "safe", true, "Safe browsing");
        label(box, new TextView(this), "Set weather city").setOnClickListener(v -> askCity());
        label(box, new TextView(this), "Clear browsing data").setOnClickListener(v -> {
            CookieManager.getInstance().removeAllCookies(null);
            WebStorage.getInstance().deleteAllData();
            web.clearCache(true);
            cfg.edit().remove("visits").apply();
            toast("Browsing data cleared");
        });
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        new AlertDialog.Builder(this).setView(scroll).setOnDismissListener(d -> web.reload()).show();
    }

    void askCity() {
        final EditText city = new EditText(this);
        city.setText(cfg.getString("city", ""));
        new AlertDialog.Builder(this).setTitle("Your city").setView(city)
            .setPositiveButton("Save", (d, i) -> { cfg.edit().putString("city", city.getText().toString().trim()).apply(); web.reload(); }).show();
    }

    void addSite() {
        LinearLayout box = column();
        final EditText name = new EditText(this);
        name.setHint("Name");
        final EditText url = new EditText(this);
        url.setHint("Website");
        box.addView(name);
        box.addView(url);
        new AlertDialog.Builder(this).setTitle("Add shortcut").setView(box).setPositiveButton("Add", (d, i) -> {
            String n = name.getText().toString().trim();
            String u = url.getText().toString().trim().replaceFirst("^https?://", "");
            if (n.isEmpty() || u.isEmpty()) return;
            getSharedPreferences("sites", MODE_PRIVATE).edit().putString("https://" + u, n).apply();
            web.reload();
        }).show();
    }

    void removeSite() {
        final SharedPreferences sites = getSharedPreferences("sites", MODE_PRIVATE);
        final List<String> urls = new ArrayList<>(sites.getAll().keySet());
        String[] names = new String[urls.size()];
        for (int i = 0; i < names.length; i++) names[i] = sites.getString(urls.get(i), "");
        new AlertDialog.Builder(this).setTitle("Tap to remove")
            .setItems(names, (d, i) -> { sites.edit().remove(urls.get(i)).apply(); web.reload(); }).show();
    }

    String tile(String url, String name) {
        String host = String.valueOf(Uri.parse(url).getHost());
        return "<a class='a' href='" + TextUtils.htmlEncode(url) + "'><i><img src='https://www.google.com/s2/favicons?sz=128&domain="
            + Uri.encode(host) + "'></i>" + TextUtils.htmlEncode(name) + "</a>";
    }

    static final String[] ZONES = {"Asia/Kolkata", "Asia/Dubai", "Europe/London", "America/New_York", "Asia/Tokyo", "Australia/Sydney"};
    static final String[] ZONE_NAMES = {"IST", "Dubai", "London", "New York", "Tokyo", "Sydney"};
    static volatile Set<String> adHosts = new HashSet<>(Arrays.asList("doubleclick.net", "googlesyndication.com", "googleadservices.com", "amazon-adsystem.com", "adnxs.com", "taboola.com", "outbrain.com", "popads.net", "propellerads.com"));

    boolean isAd(String host) {
        for (String h = host; h != null && h.indexOf('.') > 0; h = h.substring(h.indexOf('.') + 1))
            if (adHosts.contains(h)) return true;
        return false;
    }

    void loadAds() {
        new Thread(() -> {
            java.io.File file = new java.io.File(getFilesDir(), "hosts.txt");
            try {
                if (System.currentTimeMillis() - file.lastModified() > 7L * 86400000) {
                    java.io.File temp = new java.io.File(getFilesDir(), "hosts.tmp");
                    try (java.io.InputStream in = new java.net.URL("https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts").openStream()) {
                        java.nio.file.Files.copy(in, temp.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        temp.renameTo(file);
                    }
                }
            } catch (java.io.IOException ignored) { }
            try (java.io.BufferedReader in = new java.io.BufferedReader(new java.io.FileReader(file))) {
                Set<String> found = new HashSet<>(adHosts);
                String line;
                while ((line = in.readLine()) != null)
                    if (line.startsWith("0.0.0.0 ")) found.add(line.substring(8).trim());
                adHosts = found;
            } catch (java.io.IOException ignored) { }
        }).start();
    }

    String zone() { return cfg.getString("zone", "Asia/Kolkata"); }

    String when(String date) {
        try {
            java.text.SimpleDateFormat out = new java.text.SimpleDateFormat("dd MMM, hh:mm a", Locale.US);
            out.setTimeZone(java.util.TimeZone.getTimeZone(zone()));
            String label = zone().equals("Asia/Kolkata") ? " IST" : " " + zone().substring(zone().indexOf('/') + 1);
            return out.format(new java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US).parse(date)) + label;
        } catch (java.text.ParseException e) { return date; }
    }

    String news(Uri u) {
        String q = u.getQueryParameter("q"), t = u.getQueryParameter("t");
        if (q == null || q.trim().isEmpty()) q = "World";
        if (t == null) t = "7";
        StringBuilder html = new StringBuilder("<meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'><meta http-equiv='refresh' content='300'><title>News</title>"
            + "<style>body{margin:0 auto;max-width:720px;padding:16px;background:linear-gradient(180deg,#0b1026,#1c2350) fixed;color:#eef1fa;font-family:sans-serif}a{color:inherit;text-decoration:none}h1{font-family:serif;margin:6px 0 14px}"
            + "input{width:100%;box-sizing:border-box;padding:15px 22px;border:1px solid #ffffff30;border-radius:30px;background:#ffffff14;color:#fff;font-size:15px}.r{white-space:nowrap;overflow-x:auto;margin-top:10px}"
            + ".c{display:inline-block;margin-right:8px;padding:9px 16px;border-radius:20px;background:#ffffff14;font-size:13px}.on{background:linear-gradient(90deg,#6fd3ff,#b79cff);color:#111536}"
            + ".n{display:block;margin-top:16px;border-radius:20px;overflow:hidden;background:#ffffff10;box-shadow:0 8px 24px #0005}.n:active{transform:scale(.98)}.n img{width:100%;height:200px;object-fit:cover;display:block}.n div{padding:14px 16px;font-size:16px;line-height:1.4}small{display:block;margin-top:8px;color:#9fd8ff;font-size:12px}</style>");
        String base = HOME + "news?q=" + Uri.encode(q);
        html.append("<h1>VEB News</h1><form action='" + HOME + "news'><input name='q' placeholder='Search news' value='" + TextUtils.htmlEncode(q) + "'></form><div class='r'><a class='c' href='" + HOME + "'>Home</a>");
        for (String c : new String[]{"World", "India", "Sports", "Geopolitics", "Technology", "Business", "Science", "Entertainment"})
            html.append("<a class='c" + (c.equals(q) ? " on" : "") + "' href='" + HOME + "news?q=" + c + "'>" + c + "</a>");
        html.append("</div><div class='r'>");
        for (String[] r : new String[][]{{"7", "Latest"}, {"8", "This week"}, {"9", "This month"}})
            html.append("<a class='c" + (r[0].equals(t) ? " on" : "") + "' href='" + base + "&t=" + r[0] + "'>" + r[1] + "</a>");
        html.append("</div>");
        try {
            java.net.HttpURLConnection con = (java.net.HttpURLConnection) new java.net.URL("https://www.bing.com/news/search?format=rss&q=" + Uri.encode(q) + "&qft=" + Uri.encode("interval=\"" + t + "\"")).openConnection();
            con.setConnectTimeout(8000);
            con.setReadTimeout(8000);
            try (java.io.InputStream in = con.getInputStream()) {
                org.xmlpull.v1.XmlPullParser x = android.util.Xml.newPullParser();
                x.setInput(in, null);
                String title = "", link = "", date = "", image = "", source = "";
                boolean item = false;
                int count = 0;
                while (x.next() != org.xmlpull.v1.XmlPullParser.END_DOCUMENT && count < 30) {
                    if (x.getEventType() == org.xmlpull.v1.XmlPullParser.START_TAG) {
                        String tag = x.getName();
                        if (tag.equals("item")) { item = true; image = ""; source = ""; date = ""; }
                        else if (item && tag.equals("title")) title = x.nextText();
                        else if (item && tag.equals("link")) link = x.nextText();
                        else if (item && tag.equals("pubDate")) date = x.nextText();
                        else if (item && tag.endsWith("Source")) source = x.nextText();
                        else if (item && tag.endsWith("Image")) image = x.nextText();
                    } else if (x.getEventType() == org.xmlpull.v1.XmlPullParser.END_TAG && x.getName().equals("item")) {
                        String photo = image.isEmpty() ? "" : "<img loading='lazy' src='" + TextUtils.htmlEncode(image.replaceFirst("^http:", "https:") + "&w=700&h=400&c=14") + "'>";
                        html.append("<a class='n' href='" + TextUtils.htmlEncode(link.replaceFirst("^http:", "https:")) + "'>" + photo + "<div>" + TextUtils.htmlEncode(title) + "<small>" + TextUtils.htmlEncode(source) + " · " + TextUtils.htmlEncode(when(date)) + "</small></div></a>");
                        item = false;
                        count++;
                    }
                }
                if (count == 0) html.append("<p>No news found. Try another time range.</p>");
            }
        } catch (Exception e) {
            html.append("<p>Couldn't load news. Check your internet and reload.</p>");
        }
        return html.toString();
    }

    String page() {
        String city = Uri.encode(cfg.getString("city", "")).replace("'", "%27");
        StringBuilder tiles = new StringBuilder(tile("https://www.youtube.com", "YouTube") + tile("https://x.com", "X")
            + tile("https://www.instagram.com", "Instagram") + tile("https://github.com", "GitHub") + tile("https://www.wikipedia.org", "Wikipedia"));
        for (Map.Entry<String, ?> e : getSharedPreferences("sites", MODE_PRIVATE).getAll().entrySet())
            tiles.append(tile(e.getKey(), String.valueOf(e.getValue())));
        String html = ""
            + "<meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'><title>New tab</title>\n"
            + "<style>*{box-sizing:border-box;-webkit-tap-highlight-color:transparent}body{margin:0;min-height:100vh;display:flex;flex-direction:column;align-items:center;background:#01030c;color:#f3f6ff;font-family:sans-serif}a{color:inherit;text-decoration:none}\n"
            + ".w{position:fixed;left:0;top:0;width:100%;height:100%;object-fit:cover;z-index:-1}.logo{width:200px;margin-top:4vh}\n"
            + "form{display:flex;align-items:center;width:84vw;max-width:560px;height:60px;margin-top:26px;border:1.5px solid #2f6bff;border-radius:32px;background:#050a20cc;box-shadow:0 0 18px #176bff55}\n"
            + "input{flex:1;min-width:0;padding:0 24px;border:0;background:none;color:#fff;font-size:16px;outline:0}button{width:44px;height:44px;margin-right:7px;border:1px solid #354bff;border-radius:50%;background:none;color:#fff;font-size:20px}\n"
            + ".g{display:flex;flex-wrap:wrap;justify-content:center;gap:18px 12px;margin:30px 10px 18px;max-width:640px}.a{width:70px;text-align:center;font-size:12px;overflow:hidden;transition:transform .15s}.a:active{transform:scale(.9)}\n"
            + "i{display:flex;align-items:center;justify-content:center;width:56px;height:56px;margin:0 auto 9px;border-radius:50%;border:1.5px solid #3f5cff;background:#060c28;font-style:normal;font-size:24px}i img{width:32px;height:32px;border-radius:8px}\n"
            + ".r{font-size:12px;margin-bottom:14px}#m{font-size:12px;padding:11px 22px;border:1px solid #2c46c9;border-radius:30px;background:#060c28cc}.q{margin:auto 24px 18px;padding-top:40px;max-width:560px;text-align:center;font:italic 14px serif;text-shadow:0 1px 8px #000;transition:opacity .6s}</style>\n"
            + "<img class='w' src='%HOME%wall.jpg'><img class='logo' src='%HOME%logo.png'>\n"
            + "<form action='%ENGINE%'><span style='margin-left:22px;font-size:22px'>&#9906;</span><input name='q' placeholder='Search the web'><button>&#8594;</button></form>\n"
            + "<div class='g'>%TILES%<a class='a' href='%HOME%add'><i>+</i>Add</a></div><a class='r' href='%HOME%remove'>&#8854; Remove a shortcut</a>\n"
            + "<a id='m' href='%HOME%city'>Set your city for weather</a><div class='q' id='q'></div>\n"
            + "<script>var $=function(x){return document.getElementById(x)};\n"
            + "var Q=['The only way to do great work is to love what you do. — Steve Jobs','Talk is cheap. Show me the code. — Linus Torvalds','The biggest risk is not taking any risk. — Mark Zuckerberg','Your most unhappy customers are your greatest source of learning. — Bill Gates'],n=0;\n"
            + "function next(){$('q').style.opacity=0;setTimeout(function(){$('q').textContent=Q[n++%Q.length];$('q').style.opacity=1},600)}next();setInterval(next,10000);\n"
            + "function get(u){return fetch(u).then(function(r){return r.json()})}\n"
            + "var city='%CITY%';\n"
            + "if(city)get('https://geocoding-api.open-meteo.com/v1/search?count=1&name='+city).then(function(a){var p=a.results[0];return get('https://api.open-meteo.com/v1/forecast?current=temperature_2m,weather_code,is_day&timezone=auto&latitude='+p.latitude+'&longitude='+p.longitude).then(function(x){\n"
            + "var c=x.current,w=c.weather_code,s=w==0?'Clear':w<3?'Partly cloudy':w==3?'Cloudy':w<50?'Fog':(w>=71&&w<=77)||w==85||w==86?'Snow':w>=95?'Thunderstorm':'Rain';\n"
            + "$('m').textContent=(w==0?(c.is_day?'☀️ ':'🌙 '):w<4?'⛅ ':w<50?'🌫️ ':'🌧️ ')+p.name+' • '+Math.round(c.temperature_2m)+'°C • '+s+' • '+(c.is_day?'Day':'Night')+' • '+c.time.slice(11)})}).catch(function(){$('m').textContent='Weather unavailable'})</script>\n";
        return html.replace("%HOME%", HOME).replace("%ENGINE%", engine()).replace("%CITY%", city).replace("%TILES%", tiles);
    }

    void share(String text) {
        startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share"));
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (request == 1 && upload != null) {
            upload.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result, data));
            upload = null;
        }
    }

    void exitFull() {
        if (full == null) return;
        ((ViewGroup) getWindow().getDecorView()).removeView(full);
        full = null;
        getWindow().getDecorView().setSystemUiVisibility(0);
        setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        fullDone.onCustomViewHidden();
    }

    @Override public void onBackPressed() {
        if (full != null) exitFull();
        else if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
}
