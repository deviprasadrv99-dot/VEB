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
        LinearLayout top = new LinearLayout(this);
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
        bar.setBackground(pill(CARD));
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
        LinearLayout bottom = new LinearLayout(this);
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
        android.animation.ValueAnimator run = android.animation.ValueAnimator.ofFloat(0f, 3.8f);
        run.setDuration(3800);
        run.setInterpolator(new android.view.animation.LinearInterpolator());
        run.addUpdateListener(a -> {
            view.time = (Float) a.getAnimatedValue();
            view.setAlpha(Math.min(1f, (3.8f - view.time) / 0.5f));
            view.invalidate();
            if (view.time >= 3.8f) ((ViewGroup) getWindow().getDecorView()).removeView(view);
        });
        view.setOnClickListener(v -> run.end());
        run.start();
        if (cfg.getBoolean("sound", true)) chime();
    }

    void chime() {
        int rate = 22050;
        short[] wave = new short[rate * 3];
        for (int i = 0; i < wave.length; i++) {
            double t = (double) i / rate;
            double envelope = Math.min(1, t / 0.9) * Math.exp(-Math.max(0, t - 1.4) * 2.2);
            double tone = Math.sin(2 * Math.PI * 196 * t) + Math.sin(2 * Math.PI * 293.66 * t) + 0.6 * Math.sin(2 * Math.PI * 587.33 * t);
            wave[i] = (short) (tone * envelope * 2500);
        }
        android.media.AudioTrack track = new android.media.AudioTrack.Builder()
            .setAudioAttributes(new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).build())
            .setAudioFormat(new android.media.AudioFormat.Builder().setSampleRate(rate).setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT).setChannelMask(android.media.AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(android.media.AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(wave.length * 2).build();
        track.write(wave, 0, wave.length);
        track.play();
        new Handler(Looper.getMainLooper()).postDelayed(track::release, 3500);
    }

    class Intro extends View {
        float time;
        final android.graphics.Paint paint = new android.graphics.Paint(3);
        final android.graphics.Bitmap logo = android.graphics.BitmapFactory.decodeResource(getResources(), R.drawable.logo);
        final float[][] stars = new float[70][3];

        Intro(Context context) {
            super(context);
            Random random = new Random(7);
            for (float[] star : stars) {
                star[0] = random.nextFloat();
                star[1] = random.nextFloat();
                star[2] = 1 + random.nextFloat() * 2;
            }
        }

        float ease(float from, float length) {
            float p = Math.max(0, Math.min(1, (time - from) / length));
            return p * p * (3 - 2 * p);
        }

        void glow(android.graphics.Canvas c, float x, float y, float radius, int color) {
            paint.setShader(new android.graphics.RadialGradient(x, y, radius, color, color & 0x00FFFFFF, android.graphics.Shader.TileMode.CLAMP));
            c.drawCircle(x, y, radius, paint);
            paint.setShader(null);
        }

        @Override protected void onDraw(android.graphics.Canvas c) {
            float w = getWidth(), h = getHeight(), size = Math.min(w, h) * 0.62f;
            c.drawColor(0xFF03050D);
            paint.setAlpha((int) (255 * ease(0.1f, 1f)));
            glow(c, w * 0.3f, h * 0.35f, w * 0.8f, 0x55176BFF);
            glow(c, w * 0.75f, h * 0.6f, w * 0.7f, 0x44873CFF);
            paint.setColor(0xFFF3F6FF);
            for (float[] star : stars) {
                paint.setAlpha((int) (ease(0.3f, 1f) * (120 + 100 * Math.sin(time * 2 + star[0] * 30))));
                c.drawCircle(star[0] * w, star[1] * h, star[2], paint);
            }
            paint.setAlpha(255);
            float height = size * logo.getHeight() / logo.getWidth();
            float left = (w - size) / 2, top = h * 0.45f - height / 2;
            android.graphics.RectF orbit = new android.graphics.RectF(left - size * 0.08f, top + height * 0.22f, left + size * 1.08f, top + height * 0.52f);
            float spin = ease(0.5f, 1.2f);
            paint.setStyle(android.graphics.Paint.Style.STROKE);
            paint.setStrokeWidth(3);
            paint.setColor(0xFF36D9FF);
            paint.setAlpha((int) (170 * spin * (1 - ease(1.5f, 0.6f))));
            c.save();
            c.rotate(-20, orbit.centerX(), orbit.centerY());
            c.drawArc(orbit, 0, 360 * spin, false, paint);
            c.restore();
            paint.setStyle(android.graphics.Paint.Style.FILL);
            int split = (int) (logo.getHeight() * 0.69f);
            float cut = top + height * 0.69f;
            paint.setAlpha((int) (255 * ease(1.1f, 0.8f)));
            c.drawBitmap(logo, new android.graphics.Rect(0, 0, logo.getWidth(), split), new android.graphics.RectF(left, top, left + size, cut), paint);
            paint.setAlpha((int) (255 * ease(1.9f, 0.6f)));
            c.drawBitmap(logo, new android.graphics.Rect(0, split, logo.getWidth(), logo.getHeight()), new android.graphics.RectF(left, cut, left + size, top + height), paint);
            paint.setAlpha(255);
            float sweep = ease(2.0f, 0.9f);
            if (sweep > 0 && sweep < 1) {
                int layer = c.saveLayer(left, top, left + size, top + height, null);
                c.drawBitmap(logo, null, new android.graphics.RectF(left, top, left + size, top + height), paint);
                float x = left - size * 0.3f + size * 1.6f * sweep;
                paint.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_ATOP));
                paint.setShader(new android.graphics.LinearGradient(x - size * 0.15f, top, x + size * 0.15f, top + height * 0.3f,
                    new int[]{0x00FFFFFF, 0x66FFFFFF, 0x00FFFFFF}, null, android.graphics.Shader.TileMode.CLAMP));
                c.drawRect(left, top, left + size, top + height, paint);
                paint.setShader(null);
                paint.setXfermode(null);
                c.restoreToCount(layer);
            }
            float spark = (float) Math.sin(Math.PI * ease(2.1f, 1f));
            glow(c, left + size * 0.755f, top + height * 0.19f, 1 + size * 0.09f * spark, 0xCCF3F6FF);
            paint.setTextAlign(android.graphics.Paint.Align.CENTER);
            paint.setTextSize(size * 0.055f);
            paint.setLetterSpacing(0.35f);
            paint.setColor(0xFFC9D5F5);
            paint.setAlpha((int) (255 * ease(2.4f, 0.6f)));
            c.drawText("BEYOND THE WEB.", w / 2, top + height + size * 0.12f, paint);
            paint.setAlpha(255);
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
                if (u.equals(HOME)) return new WebResourceResponse("text/html", "utf-8", new ByteArrayInputStream(page().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
                if (u.equals(HOME + "logo.png")) return new WebResourceResponse("image/png", null, getResources().openRawResource(R.drawable.logo));
                return null;
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String link = r.getUrl().toString();
                if (link.startsWith(HOME)) {
                    if (link.equals(HOME) || link.startsWith(HOME + "news")) return false;
                    if (!HOME.equals(v.getUrl())) return true;
                    if (link.equals(HOME + "add")) addSite();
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
            }
            @Override public void onPageFinished(WebView v, String u) {
                drawTabs();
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

    void drawTabs() {
        strip.removeAllViews();
        for (final WebView t : tabs) {
            String title = t.getTitle();
            if (title == null || title.isEmpty()) title = "New tab";
            if (title.length() > 16) title = title.substring(0, 16) + "…";
            LinearLayout chip = new LinearLayout(this);
            GradientDrawable look = t == web ? new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFF176BFF, 0xFF873CFF}) : pill(CARD);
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
        toggle(box, "sound", true, "Startup sound");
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
        toggle(box, "effects", true, "Rain and snow effects");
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
        return "<meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'><title>New tab</title>"
            + "<link rel='stylesheet' href='https://fonts.googleapis.com/css2?family=Inter:wght@400;500&family=Source+Serif+4:ital,wght@0,400;1,400&display=swap'>"
            + "<style>*{box-sizing:border-box;-webkit-tap-highlight-color:transparent}body{margin:0;min-height:100vh;display:flex;flex-direction:column;align-items:center;font-family:Inter,sans-serif;color:#eef1fa;"
            + "background:radial-gradient(1px 1px at 20px 30px,#fff,transparent),radial-gradient(1px 1px at 90px 120px,#ffffff99,transparent),radial-gradient(1.5px 1.5px at 160px 70px,#ffffffcc,transparent),linear-gradient(180deg,#0b1026,#1b2450 60%,#2a2f66);background-size:210px 190px,170px 230px,260px 210px,100% 100%}"
            + "a{color:inherit;text-decoration:none}.logo{width:96px;height:96px;margin-top:9vh;border-radius:22px;box-shadow:0 0 50px #7fb8ff55}"
            + "form{width:84vw;max-width:520px;margin:40px 0 0}input{width:100%;padding:17px 26px;border:1px solid #ffffff30;border-radius:40px;background:#ffffff12;color:#fff;font:400 16px Inter,sans-serif;outline:0}input:focus{border-color:#8fd3ff}"
            + ".g{display:flex;flex-wrap:wrap;justify-content:center;gap:26px 14px;margin:44px 16px 20px;max-width:520px}.a{width:72px;text-align:center;font-size:12px;overflow:hidden;transition:transform .15s}.a:active{transform:scale(.9)}"
            + "i{display:flex;align-items:center;justify-content:center;width:54px;height:54px;margin:0 auto 10px;border-radius:50%;background:#ffffff14;font-style:normal;font-size:24px}i img{width:30px;height:30px;border-radius:8px}"
            + ".s{font-size:12px;color:#aab3d6;margin:8px}#m{padding:8px 16px;border-radius:20px;background:#ffffff10;color:#eef1fa}canvas{position:fixed;left:0;top:0;pointer-events:none}"
            + ".q{margin:auto 24px 20px;max-width:520px;text-align:center;font:italic 400 14px 'Source Serif 4',serif;color:#cfd6f5;transition:opacity .5s}body{background:linear-gradient(180deg,#232b63,#4b4f9e 55%,#8f7cc4)}input{background:#ffffff2e}input::placeholder{color:#e6e9ff}"
            + ".s{color:#eef0ff}.q{color:#fff}.a i{background:#ffffffe6;color:#222}.a,.s,#m{text-shadow:0 1px 3px #0007}body{background:radial-gradient(circle at 50% 18%,#354bff33,transparent 55%),linear-gradient(180deg,#03050d,#080d25)}.logo{width:150px;height:auto;border-radius:0;box-shadow:none}"
            + ".tag{letter-spacing:5px;font-size:11px;color:#c9d5f5;margin-top:4px}</style>"
            + "<img class='logo' src='" + HOME + "logo.png'><div class='tag'>BEYOND THE WEB.</div><form action='" + engine() + "'><input id='in' name='q' placeholder='Search the web'></form>"
            + "<div class='g'>" + tiles + "<a class='a' href='" + HOME + "add'><i>+</i>Add</a></div><a class='s' href='" + HOME + "remove'>Remove a shortcut</a>"
            + "<a class='s' id='m' href='" + HOME + "city'>&#10052; Tap to set your city for live weather</a><div class='q' id='q'></div><canvas id='k'></canvas><div id='nb' style='position:fixed;right:14px;bottom:90px;z-index:9;width:58px;height:58px;line-height:58px;text-align:center;border-radius:50%;background:linear-gradient(135deg,#6fd3ff,#b79cff);color:#111536;font-weight:600;font-size:13px;box-shadow:0 6px 20px #0006;touch-action:none'>News</div>"
            + "<script>var $=function(x){return document.getElementById(x)};var Q=['Talk is cheap. Show me the code. — Linus Torvalds','The biggest risk is not taking any risk. — Mark Zuckerberg','The only way to do great work is to love what you do. — Steve Jobs','Your most unhappy customers are your greatest source of learning. — Bill Gates'];"
            + "var n=Math.floor(Math.random()*Q.length);function next(){$('q').style.opacity=0;setTimeout(function(){$('q').textContent=Q[n++%Q.length];$('q').style.opacity=1},500)}next();setInterval(next,30000);$('q').onclick=next;"
            + "var HOME='" + HOME + "',TZ='" + zone() + "',city='" + city + "',on=" + cfg.getBoolean("effects", true) + ";\n"
            + "var S=localStorage,nb=$('nb'),sx,sy,ox,oy,moved;\n"
            + "if(S.nx){nb.style.left=Math.min(+S.nx,innerWidth-60)+'px';nb.style.top=Math.min(+S.ny,innerHeight-60)+'px';nb.style.right='auto'}\n"
            + "nb.ontouchstart=function(e){var t=e.touches[0],r=nb.getBoundingClientRect();sx=t.clientX;sy=t.clientY;ox=r.left;oy=r.top;moved=0};\n"
            + "nb.ontouchmove=function(e){e.preventDefault();var t=e.touches[0],x=t.clientX-sx,y=t.clientY-sy;if(Math.abs(x)+Math.abs(y)>8)moved=1;if(!moved)return;\n"
            + "nb.style.right='auto';nb.style.left=(S.nx=Math.max(0,Math.min(innerWidth-60,ox+x)))+'px';nb.style.top=(S.ny=Math.max(0,Math.min(innerHeight-60,oy+y)))+'px'};\n"
            + "nb.onclick=function(){if(!moved)location.href=HOME+'news'};\n"
            + "function fx(mode,ph){var k=$('k'),g=k.getContext('2d'),W=k.width=innerWidth,H=k.height=innerHeight,t=0,P=[],pile=[],splash=[];\n"
            + "k.style.width='100vw';k.style.height='100vh';for(var j=0;j<120;j++)P.push({x:Math.random()*W,y:Math.random()*H,z:.3+Math.random()*.7});\n"
            + "var flake=document.createElement('canvas');flake.width=flake.height=32;var f=flake.getContext('2d'),fq=f.createRadialGradient(13,12,1,16,16,16);fq.addColorStop(0,'#fff');fq.addColorStop(.55,'rgba(235,243,255,.85)');fq.addColorStop(1,'rgba(200,220,255,0)');f.fillStyle=fq;f.fillRect(0,0,32,32);\n"
            + "function glow(x,y,r,c,a){var q=g.createRadialGradient(x,y,0,x,y,r);q.addColorStop(0,'rgba('+c+','+a+')');q.addColorStop(1,'rgba('+c+',0)');g.fillStyle=q;g.fillRect(x-r,y-r,r*2,r*2)}\n"
            + "var cloud=document.createElement('canvas');cloud.width=320;cloud.height=160;var c=cloud.getContext('2d');\n"
            + "[[80,100,55],[140,75,70],[210,90,62],[250,110,45],[150,110,60]].forEach(function(p){var q=c.createRadialGradient(p[0]-12,p[1]-22,4,p[0],p[1],p[2]);q.addColorStop(0,'rgba(255,255,255,.9)');q.addColorStop(.7,'rgba(190,200,235,.55)');q.addColorStop(1,'rgba(150,160,210,0)');c.fillStyle=q;c.beginPath();c.arc(p[0],p[1],p[2],0,7);c.fill()});\n"
            + "function wipe(e){var b=$('in').getBoundingClientRect(),x=e.touches[0].clientX,y=e.touches[0].clientY;if(y<b.top-60||y>b.top+25)return;\n"
            + "for(var i=0;i<pile.length;i++){var d=Math.abs(b.left+i*6-x);if(d<45)pile[i]*=d/45*.7}\n"
            + "for(var n=0;n<3;n++)splash.push({x:x,y:b.top-6,vx:Math.random()*4-2,vy:-Math.random()*3,a:1})}\n"
            + "addEventListener('touchstart',wipe);addEventListener('touchmove',wipe);\n"
            + "var night=ph=='night',sunny=mode=='clear'&&!night;\n"
            + "var bg=mode=='snow'?(night?'#0b1530,#2b4472':'#3d5a8a,#9db8dc'):mode=='rain'?'#141b2e,#3f4f6d':mode=='cloudy'?(night?'#121a33,#333f61':'#4c6088,#97a8c8'):night?'#050a1f,#1d2857':'#1f6fd1,#8ecbff';\n"
            + "document.body.style.background='linear-gradient(180deg,'+bg+')';document.body.style.backgroundAttachment='fixed';\n"
            + "function sky(){if(sunny){var x=W*.84,y=H*.1;g.save();g.translate(x,y);g.rotate(t/500);g.fillStyle='rgba(255,246,205,.09)';for(var i=0;i<12;i++){g.rotate(Math.PI/6);g.beginPath();g.moveTo(0,0);g.lineTo(W*1.2,-40);g.lineTo(W*1.2,40);g.fill()}g.restore();glow(x,y,150,'255,230,140',.7);glow(x,y,42,'255,252,225',1)}\n"
            + "else if(night&&mode=='clear'){P.forEach(function(p,j){if(j%2)return;g.fillStyle='rgba(255,255,255,'+(.4+.4*Math.sin(t/30+j))+')';g.fillRect(p.x,p.y*.6,p.z*2,p.z*2)});glow(W*.84,H*.1,90,'200,215,255',.35);glow(W*.84,H*.1,26,'245,248,255',1)}}\n"
            + "(function d(){if(k.width!=innerWidth||k.height!=innerHeight){W=k.width=innerWidth;H=k.height=innerHeight}g.clearRect(0,0,W,H);t++;sky();var b=$('in').getBoundingClientRect(),n=Math.floor(b.width/6);\n"
            + "if(mode=='cloudy'||mode=='rain'||sunny)for(var i=0;i<6;i++){var z=.6+(i%3)*.3,x=(i*W/4+t*z*.3)%(W+320*z)-320*z;g.globalAlpha=mode=='cloudy'?.7:mode=='rain'?.3:.55;g.drawImage(cloud,x,(i%3)*55-20,320*z,160*z)}g.globalAlpha=1;\n"
            + "if(mode=='rain'){g.lineCap='round';P.forEach(function(p){var old=p.y;p.y+=8+p.z*12;p.x-=p.z*1.5;g.strokeStyle='rgba(190,225,255,'+p.z*.75+')';g.lineWidth=p.z*2;g.beginPath();g.moveTo(p.x,p.y);g.lineTo(p.x+p.z*3,p.y-p.z*22);g.stroke();\n"
            + "var hit=p.z>.6&&p.x>b.left+20&&p.x<b.right-20&&old<b.top&&p.y>=b.top;if(hit)splash.push({x:p.x,y:b.top,r:1,a:.9});if(hit||p.y>H){p.y=-20;p.x=Math.random()*W}})}\n"
            + "if(mode=='snow'){P.forEach(function(p){var old=p.y,r=p.z*p.z*5+1;p.y+=.4+p.z*1.6;p.x+=Math.sin(t/40+p.z*20)*p.z*.7;g.globalAlpha=p.z;g.drawImage(flake,p.x-r,p.y-r,r*2.4,r*2.4);g.globalAlpha=1;\n"
            + "if(p.z>.5&&p.x>b.left+18&&p.x<b.right-18&&old<b.top&&p.y>=b.top){var m=Math.floor((p.x-b.left)/6);for(var o=-4;o<5;o++){var q=m+o;if(q>2&&q<n-2)pile[q]=Math.min((pile[q]||0)+(5-Math.abs(o))*.22,26)}p.y=-9;p.x=Math.random()*W}if(p.y>H){p.y=-9;p.x=Math.random()*W}});\n"
            + "for(var i=1;i<n;i++)pile[i]=((pile[i-1]||0)+(pile[i]||0)*4+(pile[i+1]||0))/6;\n"
            + "var q=g.createLinearGradient(0,b.top-26,0,b.top+6);q.addColorStop(0,'#fff');q.addColorStop(1,'#a9c4ee');g.fillStyle=q;g.shadowColor='rgba(10,20,60,.5)';g.shadowBlur=8;g.shadowOffsetY=4;g.beginPath();g.moveTo(b.left+12,b.top+4);\n"
            + "for(var i=2;i<n-2;i++){var x=b.left+i*6;g.quadraticCurveTo(x,b.top+3-(pile[i]||0),x+3,b.top+3-((pile[i]||0)+(pile[i+1]||0))/2)}g.lineTo(b.right-12,b.top+4);g.fill();g.shadowBlur=0;g.shadowOffsetY=0}\n"
            + "splash=splash.filter(function(s){s.a-=.04;if(s.a<=0)return false;if(s.r){s.r+=.8;g.strokeStyle='rgba(200,230,255,'+s.a+')';g.lineWidth=1;g.beginPath();g.ellipse(s.x,s.y,s.r*1.6,s.r*.5,0,0,7);g.stroke()}else{s.x+=s.vx;s.y+=s.vy;s.vy+=.15;glow(s.x,s.y,5,'255,255,255',s.a)}return true});\n"
            + "requestAnimationFrame(d)})()}\n"
            + "function get(u){return fetch(u).then(function(r){return r.json()})}\n"
            + "var name=decodeURIComponent(city).trim(),key=name.toLowerCase();\n"
            + "var cold=/\\b(srinagar|kashmir|gulmarg|pahalgam|sonamarg|leh|ladakh|manali|shimla|auli|sikkim|antarctica|iceland|greenland|siberia|alaska)\\b/i.test(name);\n"
            + "var LAND={africa:[2,21],asia:[34,100],europe:[50,15],'north america':[45,-100],'south america':[-15,-60],australia:[-25,134],oceania:[-22,140],antarctica:[-78,0]};\n"
            + "function mins(s){return +s.slice(11,13)*60+ +s.slice(14,16)}\n"
            + "if(city){var place=LAND[key]?Promise.resolve({name:name,latitude:LAND[key][0],longitude:LAND[key][1]}):get('https://geocoding-api.open-meteo.com/v1/search?count=1&name='+city).then(function(a){return a.results[0]});\n"
            + "place.then(function(p){return get('https://api.open-meteo.com/v1/forecast?current=temperature_2m,weather_code,is_day&daily=sunrise,sunset&timezone=auto&latitude='+p.latitude+'&longitude='+p.longitude).then(function(x){\n"
            + "var v=x.current,w=v.weather_code,now=mins(v.time),up=mins(x.daily.sunrise[0]),down=mins(x.daily.sunset[0]);\n"
            + "var ph=now>=up-30&&now<up+150?'morning':now>=down-120&&now<=down+45?'evening':v.is_day?'day':'night';\n"
            + "var mode=cold||(w>=71&&w<=77)||w==85||w==86?'snow':w>=51?'rain':w<=1?'clear':'cloudy';\n"
            + "$('m').textContent=p.name+' · '+Math.round(v.temperature_2m)+'°C · '+(cold?'snow scene':mode)+' · '+ph+' · '+new Date().toLocaleTimeString('en-IN',{timeZone:TZ,hour:'2-digit',minute:'2-digit'})+' '+(TZ=='Asia/Kolkata'?'IST':TZ.split('/').pop());if(on)fx(mode,ph)})}).catch(function(){$('m').textContent='Weather unavailable. Tap to change place';if(on&&cold)fx('snow','night')})}\n"
            + "</script>\n";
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
