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
    static final int BG = 0xFF1C2350, CARD = 0xFF343D72, CYAN = 0xFF4FD8FF, VIOLET = 0xFF9B6BFF, SILVER = 0xFFD9DEE7;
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
                if (u.equals(HOME)) return new WebResourceResponse("text/html", "utf-8", new ByteArrayInputStream(page().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
                if (u.equals(HOME + "logo.png")) return new WebResourceResponse("image/png", null, getResources().openRawResource(R.drawable.icon));
                return null;
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String link = r.getUrl().toString();
                if (link.startsWith(HOME)) {
                    if (link.equals(HOME)) return false;
                    if (!HOME.equals(v.getUrl())) return true;
                    if (link.equals(HOME + "add")) addSite();
                    else if (link.equals(HOME + "remove")) removeSite();
                    else if (link.equals(HOME + "city")) askCity();
                    else if (link.startsWith(HOME + "share")) share(r.getUrl().getQueryParameter("q"));
                    return true;
                }
                String scheme = r.getUrl().getScheme();
                if ("http".equals(scheme) || "https".equals(scheme)) return false;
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
            GradientDrawable look = t == web ? new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFF6FD3FF, 0xFFB79CFF}) : pill(CARD);
            look.setCornerRadius(100);
            chip.setBackground(look);
            int color = t == web ? 0xFF111536 : 0xFFEEF1FA;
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
        toggle(box, "desktop", false, "Desktop site");
        toggle(box, "zoom", false, "Pinch to zoom");
        toggle(box, "js", true, "JavaScript");
        toggle(box, "images", true, "Load images");
        toggle(box, "cookies", true, "Allow cookies");
        toggle(box, "third", false, "Third-party cookies");
        toggle(box, "safe", true, "Safe browsing");
        toggle(box, "effects", true, "Weather effects");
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
            + ".s{color:#eef0ff}.q{color:#fff}.a i{background:#d9f2ff}.a:nth-child(2n) i{background:#ffe3f1}.a:nth-child(3n) i{background:#e6ffe9;color:#222}.a i{color:#222}</style>"
            + "<img class='logo' src='" + HOME + "logo.png'><form action='" + engine() + "'><input id='in' name='q' placeholder='Search the web'></form>"
            + "<div class='g'>" + tiles + "<a class='a' href='" + HOME + "add'><i>+</i>Add</a></div><a class='s' href='" + HOME + "remove'>Remove a shortcut</a>"
            + "<a class='s' id='m' href='" + HOME + "city'>&#10052; Tap to set your city for live weather</a><div class='q' id='q'></div><canvas id='k'></canvas>"
            + "<script>var $=function(x){return document.getElementById(x)};var Q=['Talk is cheap. Show me the code. — Linus Torvalds','The biggest risk is not taking any risk. — Mark Zuckerberg','The only way to do great work is to love what you do. — Steve Jobs','Your most unhappy customers are your greatest source of learning. — Bill Gates'];"
            + "var n=Math.floor(Math.random()*Q.length);function next(){$('q').style.opacity=0;setTimeout(function(){$('q').textContent=Q[n++%Q.length];$('q').style.opacity=1},500)}next();setInterval(next,30000);$('q').onclick=next;"
            + "function fx(mode,day){var k=$('k'),g=k.getContext('2d'),W=k.width=innerWidth,H=k.height=innerHeight,P=[],pile=[],t=0;for(var j=0;j<130;j++)P.push([Math.random()*W,Math.random()*H,Math.random()*2+1]);"
            + "function wipe(e){var b=$('in').getBoundingClientRect(),x=e.touches[0].clientX,y=e.touches[0].clientY;if(y>b.top-45&&y<b.top+25)for(var c=Math.floor((x-30)/4);c<=(x+30)/4;c++)pile[c]=0}"
            + "addEventListener('touchstart',wipe);addEventListener('touchmove',wipe);"
            + "(function d(){g.clearRect(0,0,W,H);t++;var b=$('in').getBoundingClientRect(),r=mode=='rain',sn=mode=='snow';"
            + "if(mode=='clear'&&day){var q=g.createRadialGradient(W,0,0,W,0,W*.8);q.addColorStop(0,'rgba(255,205,90,'+(.55+.08*Math.sin(t/40))+')');q.addColorStop(1,'rgba(255,205,90,0)');g.fillStyle=q;g.fillRect(0,0,W,H)}"
            + "else if(mode=='clear'){g.fillStyle='#fff';P.forEach(function(p,j){g.globalAlpha=.4+.4*Math.sin(t/30+j);g.fillRect(p[0],p[1]/2,p[2],p[2])});g.globalAlpha=1}"
            + "else if(mode=='cloudy'){g.fillStyle='#ffffff0a';P.slice(0,18).forEach(function(p){p[0]=(p[0]+p[2]*.2)%(W+200);g.beginPath();g.arc(p[0]-100,p[1]*.5,40+p[2]*25,0,7);g.fill()})}"
            + "else{g.fillStyle=r?'#bfe4ffcc':'#fff';P.forEach(function(p){var old=p[1];p[1]+=r?p[2]*5+4:p[2]*.7;if(sn)p[0]+=Math.sin(p[1]/30)*.5;"
            + "var hit=p[0]>b.left+20&&p[0]<b.right-20&&old<b.top&&p[1]>=b.top;if(hit){if(r)g.fillRect(p[0]-4,b.top-3,9,2);else{var c=Math.floor(p[0]/4);for(var o=-2;o<3;o++)pile[c+o]=Math.min((pile[c+o]||0)+1.4-Math.abs(o)*.4,22)}}"
            + "if(hit||p[1]>H){p[1]=-9;p[0]=Math.random()*W}if(r)g.fillRect(p[0],p[1],1,p[2]*7);else{g.beginPath();g.arc(p[0],p[1],p[2]+.5,0,7);g.fill()}});"
            + "pile.forEach(function(h,c){if(h>.5)g.fillRect(c*4,b.top-h+3,5,h)})}requestAnimationFrame(d)})()}"
            + "var city='" + city + "',on=" + cfg.getBoolean("effects", true) + ";function get(u){return fetch(u).then(function(r){return r.json()})}"
            + "var cold=/\\b(srinagar|kashmir|gulmarg|pahalgam|sonamarg|leh|ladakh|manali|shimla|auli|sikkim|antarctica|iceland|greenland|siberia|alaska|canada|russia|norway|finland|switzerland)\\b/i.test(decodeURIComponent(city));"
            + "if(cold){$('m').textContent=decodeURIComponent(city)+' · snow scene';if(on)fx('snow',0)}else if(city)get('https://geocoding-api.open-meteo.com/v1/search?count=1&name='+city).then(function(a){var c=a.results[0];return get('https://api.open-meteo.com/v1/forecast?current=temperature_2m,weather_code,is_day&latitude='+c.latitude+'&longitude='+c.longitude).then(function(x){"
            + "var v=x.current,w=v.weather_code,mode=(w>=71&&w<=77)||w==85||w==86?'snow':w>=51?'rain':w<=1?'clear':'cloudy';$('m').textContent=c.name+' · '+Math.round(v.temperature_2m)+'°C · '+(mode=='clear'?(v.is_day?'sunny':'clear night'):mode);if(on)fx(mode,v.is_day)})}).catch(function(){$('m').textContent='Weather unavailable. Tap to change city'})</script>";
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
