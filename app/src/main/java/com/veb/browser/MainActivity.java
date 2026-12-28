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
    static final int BG = 0xFF05070F, CARD = 0xFF141A2E, CYAN = 0xFF4FD8FF, VIOLET = 0xFF9B6BFF, SILVER = 0xFFD9DEE7;
    final List<WebView> tabs = new ArrayList<>();
    WebView web;
    EditText bar;
    ProgressBar progress;
    FrameLayout holder;
    LinearLayout strip;
    SharedPreferences cfg;
    ValueCallback<Uri[]> upload;
    Typeface bold;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        cfg = getSharedPreferences("settings", MODE_PRIVATE);
        bold = Typeface.create("sans-serif-condensed", Typeface.BOLD);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);
        LinearLayout root = column();
        root.setBackgroundColor(BG);
        strip = new LinearLayout(this);
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.addView(strip);
        root.addView(scroll);
        LinearLayout top = new LinearLayout(this);
        bar = new EditText(this);
        bar.setSingleLine();
        bar.setTypeface(bold);
        bar.setTextColor(SILVER);
        bar.setHintTextColor(0xFF7C87A6);
        bar.setBackground(pill(CARD));
        bar.setPadding(40, 24, 40, 24);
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
        b.setTextSize(17);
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
        else url = "https://www.google.com/search?q=" + Uri.encode(s);
        web.loadUrl(url);
        bar.clearFocus();
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(bar.getWindowToken(), 0);
    }

    void address(String u) {
        bar.setHint(cfg.getBoolean("private", false) ? "Private: history off" : "Search or type URL");
        if (!bar.hasFocus()) bar.setText(u == null || u.startsWith(HOME) ? "" : u);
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
        s.setLoadWithOverviewMode(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setGeolocationEnabled(false);
        s.setSafeBrowsingEnabled(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, false);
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
            if (title.length() > 14) title = title.substring(0, 14) + "…";
            button(strip, title, v -> show(t)).setBackground(pill(t == web ? VIOLET : CARD));
            button(strip, "×", v -> {
                int i = tabs.indexOf(t);
                tabs.remove(i);
                if (t == web) holder.removeAllViews();
                t.destroy();
                if (tabs.isEmpty()) newTab(HOME);
                else if (t == web) show(tabs.get(Math.max(0, i - 1)));
                else drawTabs();
            });
        }
    }

    void showMenu(View anchor) {
        PopupMenu m = new PopupMenu(this, anchor);
        for (String item : new String[]{"Add bookmark", "Bookmarks", "History", "Downloads", "Desktop site", "Share page", "Settings"}) m.getMenu().add(item);
        m.setOnMenuItemClickListener(item -> {
            String c = item.getTitle().toString();
            SharedPreferences marks = getSharedPreferences("bookmarks", MODE_PRIVATE);
            if (c.equals("Settings")) showSettings();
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
        t.setPadding(48, 36, 48, 36);
        box.addView(t);
        return t;
    }

    void showSettings() {
        LinearLayout box = column();
        box.setBackgroundColor(BG);
        label(box, new TextView(this), "VEB SETTINGS").setTextColor(CYAN);
        Switch priv = new Switch(this);
        label(box, priv, "Private (no history)");
        priv.setChecked(cfg.getBoolean("private", false));
        priv.setOnCheckedChangeListener((v, on) -> { cfg.edit().putBoolean("private", on).apply(); address(web.getUrl()); });
        Switch fx = new Switch(this);
        label(box, fx, "Weather effects");
        fx.setChecked(cfg.getBoolean("effects", true));
        fx.setOnCheckedChangeListener((v, on) -> { cfg.edit().putBoolean("effects", on).apply(); web.reload(); });
        label(box, new TextView(this), "Set weather city").setOnClickListener(v -> askCity());
        label(box, new TextView(this), "Clear browsing data").setOnClickListener(v -> {
            CookieManager.getInstance().removeAllCookies(null);
            WebStorage.getInstance().deleteAllData();
            web.clearCache(true);
            cfg.edit().remove("visits").apply();
            toast("Browsing data cleared");
        });
        new AlertDialog.Builder(this).setView(box).show();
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
            + "<link rel='stylesheet' href='https://fonts.googleapis.com/css2?family=Exo+2:wght@600;800&display=swap'>"
            + "<style>*{box-sizing:border-box;-webkit-tap-highlight-color:transparent}body{margin:0;min-height:100vh;display:flex;flex-direction:column;align-items:center;font-family:'Exo 2',sans-serif;font-weight:600;color:#d9dee7;background:radial-gradient(circle at 50% 20%,#17224a,#05070f 65%)}"
            + "a{color:inherit;text-decoration:none}.logo{width:130px;height:130px;margin-top:5vh;border-radius:30px;box-shadow:0 0 40px #4fd8ff55;transition:transform .3s}.logo:active{transform:rotate(-6deg) scale(1.1)}"
            + "form{width:86vw;max-width:560px;margin-top:28px;padding:2px;border-radius:40px;background:linear-gradient(90deg,#4fd8ff,#9b6bff)}input{display:block;width:100%;padding:16px 24px;border:0;border-radius:40px;background:#0b1020;color:#d9dee7;font:600 17px 'Exo 2',sans-serif;outline:0}"
            + ".g{display:flex;flex-wrap:wrap;justify-content:center;gap:12px;margin:30px 12px 12px;max-width:600px}.a{width:80px;padding:12px 4px;text-align:center;font-size:12px;overflow:hidden;border-radius:20px;background:#ffffff0d;border:1px solid #9b6bff44;transition:transform .15s}.a:active{transform:scale(.88);border-color:#4fd8ff}"
            + "i{display:block;width:44px;height:44px;margin:0 auto 8px;font-style:normal;font-size:28px;line-height:44px}i img{width:44px;height:44px;border-radius:12px}.s{font-size:12px;color:#8893b5;margin:6px}canvas{position:fixed;left:0;top:0;pointer-events:none}"
            + ".q{margin:auto 12px 10px;max-width:520px;padding:8px 16px;text-align:center;font-size:13px;font-weight:800;border-radius:30px;background:#ffffff0d;transition:opacity .5s}</style>"
            + "<img class='logo' src='" + HOME + "logo.png'><form action='https://www.google.com/search'><input id='in' name='q' placeholder='Search the web'></form>"
            + "<div class='g'>" + tiles + "<a class='a' href='" + HOME + "add'><i>+</i>Add</a></div><a class='s' href='" + HOME + "remove'>Remove a shortcut</a>"
            + "<a class='s' id='m' href='" + HOME + "city'>Set your city for live weather</a><div class='q' id='q'></div><canvas id='k'></canvas>"
            + "<script>var $=function(x){return document.getElementById(x)};var Q=['Talk is cheap. Show me the code. — Linus Torvalds','The biggest risk is not taking any risk. — Mark Zuckerberg','The only way to do great work is to love what you do. — Steve Jobs','Your most unhappy customers are your greatest source of learning. — Bill Gates'];"
            + "var n=Math.floor(Math.random()*Q.length);function next(){$('q').style.opacity=0;setTimeout(function(){$('q').textContent=Q[n++%Q.length];$('q').style.opacity=1},500)}next();setInterval(next,30000);$('q').onclick=next;"
            + "function fx(mode,day){var k=$('k'),g=k.getContext('2d'),W=k.width=innerWidth,H=k.height=innerHeight,P=[],pile=[],t=0;for(var j=0;j<110;j++)P.push([Math.random()*W,Math.random()*H,Math.random()*2+1]);"
            + "(function d(){g.clearRect(0,0,W,H);t++;var b=$('in').getBoundingClientRect();"
            + "if(mode=='clear'&&day){var s=g.createRadialGradient(W,0,0,W,0,W*.8);s.addColorStop(0,'rgba(255,200,80,'+(.45+.08*Math.sin(t/40))+')');s.addColorStop(1,'rgba(255,200,80,0)');g.fillStyle=s;g.fillRect(0,0,W,H)}"
            + "else if(mode=='clear'){g.fillStyle='#fff';P.forEach(function(p,j){g.globalAlpha=.4+.4*Math.sin(t/30+j);g.fillRect(p[0],p[1]/2,p[2],p[2])});g.globalAlpha=1}"
            + "else if(mode=='rain'||mode=='snow'){var r=mode=='rain';g.fillStyle=r?'#7fc8ffaa':'#fff';P.forEach(function(p){var old=p[1];p[1]+=r?p[2]*5+4:p[2]*.6;if(!r)p[0]+=Math.sin(p[1]/30)*.4;"
            + "var hit=p[0]>b.left+20&&p[0]<b.right-20&&old<b.top&&p[1]>=b.top;if(hit){if(r)g.fillRect(p[0]-4,b.top-3,9,2);else{var c=Math.floor(p[0]/4);pile[c]=Math.min((pile[c]||0)+1.5,12)}}"
            + "if(hit||p[1]>H){p[1]=-9;p[0]=Math.random()*W}if(r)g.fillRect(p[0],p[1],1,p[2]*7);else{g.beginPath();g.arc(p[0],p[1],p[2],0,7);g.fill()}});"
            + "pile.forEach(function(h,c){g.beginPath();g.arc(c*4,b.top-h/3,h/2+1,0,7);g.fill()})}requestAnimationFrame(d)})()}"
            + "var city='" + city + "',on=" + cfg.getBoolean("effects", true) + ";function get(u){return fetch(u).then(function(r){return r.json()})}"
            + "if(city)get('https://geocoding-api.open-meteo.com/v1/search?count=1&name='+city).then(function(a){var c=a.results[0];return get('https://api.open-meteo.com/v1/forecast?current=temperature_2m,weather_code,is_day&latitude='+c.latitude+'&longitude='+c.longitude).then(function(x){"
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

    @Override public void onBackPressed() {
        if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
}
