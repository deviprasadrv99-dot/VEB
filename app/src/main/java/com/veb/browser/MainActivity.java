package com.veb.browser;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.*;
import android.util.Patterns;
import android.view.*;
import android.view.inputmethod.*;
import android.webkit.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    static final String HOME = "https://veb.home/";
    final java.util.concurrent.atomic.AtomicInteger blocked = new java.util.concurrent.atomic.AtomicInteger();
    LinearLayout strip;
    final List<WebView> tabs = new ArrayList<>();
    WebView web;
    EditText bar;
    ProgressBar progress;
    FrameLayout holder;
    Button tabButton;
    ValueCallback<Uri[]> upload;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        loadList();
        LinearLayout root = column();
        int dark = 0xFF07070D;
        root.setBackgroundColor(dark);
        getWindow().setStatusBarColor(dark);
        getWindow().setNavigationBarColor(dark);
        getWindow().getDecorView().setSystemUiVisibility(0);
        strip = new LinearLayout(this);
        HorizontalScrollView scroller = new HorizontalScrollView(this);
        scroller.addView(strip);
        root.addView(scroller);
        LinearLayout top = new LinearLayout(this);
        bar = new EditText(this);
        bar.setSingleLine();
        bar.setTextColor(0xFFFFFFFF);
        bar.setHintTextColor(0xFF9A9AAB);
        android.graphics.drawable.GradientDrawable pill = new android.graphics.drawable.GradientDrawable();
        pill.setColor(0xFF17172A);
        pill.setCornerRadius(100);
        bar.setBackground(pill);
        bar.setPadding(40, 24, 40, 24);
        bar.setHint("Search or type URL");
        bar.setSelectAllOnFocus(true);
        bar.setImeOptions(EditorInfo.IME_ACTION_GO);
        bar.setOnEditorActionListener((v, id, e) -> { go(bar.getText().toString()); return true; });
        top.addView(bar, new LinearLayout.LayoutParams(0, -2, 1));
        tabButton = button(top, "1", v -> showTabs(), false);
        button(top, "⋮", this::showMenu, false);
        root.addView(top);
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(0xFF00E5FF));
        root.addView(progress, new LinearLayout.LayoutParams(-1, 8));
        holder = new FrameLayout(this);
        root.addView(holder, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout bottom = new LinearLayout(this);
        button(bottom, "◀", v -> { if (web.canGoBack()) web.goBack(); }, true);
        button(bottom, "▶", v -> { if (web.canGoForward()) web.goForward(); }, true);
        button(bottom, "⌂", v -> web.loadUrl(HOME), true);
        button(bottom, "⟳", v -> web.reload(), true);
        button(bottom, "＋", v -> newTab(HOME), true);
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

    Button button(LinearLayout row, String text, View.OnClickListener click, boolean stretch) {
        Button b = new Button(this, null, android.R.attr.borderlessButtonStyle);
        b.setText(text);
        b.setTextSize(18);
        b.setTextColor(0xFFFFFFFF);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setOnClickListener(click);
        row.addView(b, new LinearLayout.LayoutParams(stretch ? 0 : 130, -2, stretch ? 1 : 0));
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

    static final String[] ADS = {"doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "adservice.google.com", "amazon-adsystem.com", "adnxs.com", "taboola.com", "outbrain.com",
        "popads.net", "popcash.net", "propellerads.com", "adsterra.com", "criteo.com", "criteo.net",
        "pubmatic.com", "rubiconproject.com", "openx.net", "media.net", "mgid.com", "smartadserver.com"};

    static volatile Set<String> list = new HashSet<>();

    void loadList() {
        new Thread(() -> {
            java.io.File file = new java.io.File(getFilesDir(), "hosts.txt");
            readList(file);
            if (System.currentTimeMillis() - file.lastModified() < 7L * 86400000) return;
            java.io.File temp = new java.io.File(getFilesDir(), "hosts.tmp");
            try (java.io.InputStream in = new java.net.URL("https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts").openStream()) {
                java.nio.file.Files.copy(in, temp.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                if (temp.renameTo(file)) readList(file);
            } catch (java.io.IOException ignored) { }
        }).start();
    }

    void readList(java.io.File file) {
        Set<String> found = new HashSet<>();
        try (java.io.BufferedReader in = new java.io.BufferedReader(new java.io.FileReader(file))) {
            String line;
            while ((line = in.readLine()) != null) {
                String[] parts = line.split("\\s+");
                if (parts.length > 1 && parts[0].equals("0.0.0.0") && !parts[1].equals("0.0.0.0")) found.add(parts[1]);
            }
            list = found;
        } catch (java.io.IOException ignored) { }
    }

    static boolean isAd(String host) {
        if (host == null) return false;
        for (String ad : ADS)
            if (host.equals(ad) || host.endsWith("." + ad)) return true;
        for (String h = host; h.indexOf('.') > 0; h = h.substring(h.indexOf('.') + 1))
            if (list.contains(h)) return true;
        return false;
    }

    void newTab(String url) {
        WebView w = new WebView(this);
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
                if (HOME.equals(r.getUrl().toString()))
                    return new WebResourceResponse("text/html", "utf-8", new java.io.ByteArrayInputStream(page().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
                if ((HOME + "logo.png").equals(r.getUrl().toString()))
                    return new WebResourceResponse("image/png", null, getResources().openRawResource(R.drawable.icon));
                if (!r.isForMainFrame() && isAd(r.getUrl().getHost()) && blocked.incrementAndGet() > 0)
                    return new WebResourceResponse("text/plain", "utf-8", new java.io.ByteArrayInputStream(new byte[0]));
                return null;
            }
            @Override public void onPageStarted(WebView v, String u, Bitmap icon) {
                if (v == web) bar.setText(HOME.equals(u) ? "" : u);
            }
            @Override public void doUpdateVisitedHistory(WebView v, String u, boolean reload) {
                if (v == web && !bar.hasFocus()) bar.setText(HOME.equals(u) ? "" : u);
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String link = r.getUrl().toString();
                if (link.startsWith(HOME)) {
                    if (!HOME.equals(v.getUrl())) return !HOME.equals(link);
                    if (link.equals(HOME + "add")) { addSite(); return true; }
                    if (link.equals(HOME + "remove")) { removeSite(); return true; }
                    return false;
                }
                String scheme = r.getUrl().getScheme();
                if ("http".equals(scheme) || "https".equals(scheme)) return false;
                if ("tel".equals(scheme) || "mailto".equals(scheme) || "upi".equals(scheme)) {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl())); }
                    catch (ActivityNotFoundException e) { toast("No app can open this link"); }
                }
                return true;
            }
        });
        w.setWebChromeClient(new WebChromeClient() {
            @Override public void onReceivedTitle(WebView v, String t) { drawTabs(); }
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
        bar.setText(HOME.equals(w.getUrl()) ? "" : w.getUrl());
        progress.setVisibility(View.INVISIBLE);
        tabButton.setText(String.valueOf(tabs.size()));
        drawTabs();
    }

    void drawTabs() {
        strip.removeAllViews();
        for (final WebView t : tabs) {
            String title = t.getTitle();
            if (title == null || title.isEmpty()) title = "New tab";
            if (title.length() > 14) title = title.substring(0, 14) + "…";
            Button name = chip(title, v -> show(t));
            android.graphics.drawable.GradientDrawable tab = new android.graphics.drawable.GradientDrawable();
            tab.setColor(t == web ? 0xFF7B2FF7 : 0xFF17172A);
            tab.setCornerRadius(100);
            name.setBackground(tab);
            chip("×", v -> {
                if (t == web) { closeTab(); return; }
                tabs.remove(t);
                t.destroy();
                tabButton.setText(String.valueOf(tabs.size()));
                drawTabs();
            });
        }
        chip("+", v -> newTab(HOME));
    }

    Button chip(String text, View.OnClickListener click) {
        Button b = new Button(this, null, android.R.attr.borderlessButtonStyle);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(0xFFFFFFFF);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setOnClickListener(click);
        strip.addView(b);
        return b;
    }

    void addSite() {
        LinearLayout box = column();
        final EditText name = new EditText(this);
        name.setHint("Name");
        final EditText url = new EditText(this);
        url.setHint("Website, e.g. github.com");
        box.addView(name);
        box.addView(url);
        new AlertDialog.Builder(this).setTitle("Add shortcut").setView(box)
            .setPositiveButton("Add", (d, i) -> {
                String n = name.getText().toString().trim();
                String u = url.getText().toString().trim().replaceFirst("^https?://", "");
                if (n.isEmpty() || u.isEmpty()) { toast("Fill in both boxes"); return; }
                getSharedPreferences("sites", MODE_PRIVATE).edit().putString("https://" + u, n).apply();
                web.reload();
            }).setNegativeButton("Cancel", null).show();
    }

    void removeSite() {
        final SharedPreferences sites = getSharedPreferences("sites", MODE_PRIVATE);
        final List<String> urls = new ArrayList<>(sites.getAll().keySet());
        if (urls.isEmpty()) { toast("No added shortcuts yet"); return; }
        String[] names = new String[urls.size()];
        for (int i = 0; i < names.length; i++) names[i] = sites.getString(urls.get(i), "");
        new AlertDialog.Builder(this).setTitle("Tap to remove")
            .setItems(names, (d, i) -> { sites.edit().remove(urls.get(i)).apply(); web.reload(); }).show();
    }

    String tile(String url, String name) {
        String host = Uri.parse(url).getHost();
        return "<a class='a' href='" + android.text.TextUtils.htmlEncode(url) + "'><i><img src='https://www.google.com/s2/favicons?sz=128&domain="
            + Uri.encode(host == null ? "" : host) + "'></i>" + android.text.TextUtils.htmlEncode(name) + "</a>";
    }

    String page() {
        StringBuilder tiles = new StringBuilder();
        tiles.append(tile("https://www.youtube.com", "YouTube"));
        tiles.append(tile("https://web.whatsapp.com", "WhatsApp"));
        tiles.append(tile("https://www.instagram.com", "Instagram"));
        tiles.append(tile("https://github.com", "GitHub"));
        tiles.append(tile("https://www.wikipedia.org", "Wikipedia"));
        for (Map.Entry<String, ?> e : getSharedPreferences("sites", MODE_PRIVATE).getAll().entrySet())
            tiles.append(tile(e.getKey(), String.valueOf(e.getValue())));
        tiles.append("<a class='a' href='" + HOME + "add'><i>+</i>Add</a>");
        return "<meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'><title>New tab</title>"
            + "<style>*{box-sizing:border-box;-webkit-tap-highlight-color:transparent}body{margin:0;min-height:100vh;display:flex;flex-direction:column;align-items:center;"
            + "font-family:sans-serif;color:#fff;background:radial-gradient(circle at 15% 10%,#00e5ff33,transparent 45%),radial-gradient(circle at 85% 30%,#ff2d7533,transparent 45%),#07070d}"
            + "a{color:#fff;text-decoration:none}.logo{width:120px;height:120px;margin-top:6vh;filter:drop-shadow(0 0 24px #7b2ff7aa)}"
            + "h2{font-weight:600;margin:14px 0 20px}form{width:86vw;max-width:560px;padding:2px;border-radius:40px;background:linear-gradient(90deg,#00e5ff,#7b2ff7,#ff2d75)}"
            + "input{display:block;width:100%;padding:16px 24px;border:0;border-radius:40px;background:#0d0d18;color:#fff;font-size:17px;outline:0}"
            + ".g{display:flex;flex-wrap:wrap;justify-content:center;gap:12px;margin:28px 12px 14px;max-width:600px}"
            + ".a{width:82px;padding:12px 4px;text-align:center;font-size:12px;overflow:hidden;border-radius:20px;background:#ffffff0d;border:1px solid #ffffff1a;transition:transform .15s}"
            + ".a:active{transform:scale(.9)}i{display:block;width:48px;height:48px;margin:0 auto 8px;line-height:48px;font-style:normal;font-size:28px}i img{width:44px;height:44px;border-radius:12px}"
            + ".s{color:#9a9ab5;font-size:13px;margin:6px}.q{margin:auto 16px 20px;width:86vw;max-width:560px;min-height:120px;padding:20px;border-radius:22px;background:#ffffff0d;border:1px solid #ffffff1a}"
            + "#c{transition:opacity .8s,transform .8s}.h{opacity:0;transform:translateY(10px)}#t{font-size:18px;line-height:1.5}#n{text-align:right;color:#00e5ff;margin-top:10px}</style>"
            + "<img class='logo' src='" + HOME + "logo.png'><h2 id='w'></h2>"
            + "<form action='https://www.google.com/search'><input name='q' placeholder='Search the web'></form>"
            + "<div class='g'>" + tiles + "</div><a class='s' href='" + HOME + "remove'>Remove a shortcut</a>"
            + "<div class='s'>&#128737; " + blocked.get() + " ads and trackers blocked</div>"
            + "<div class='q'><div id='c'><div id='t'></div><div id='n'></div></div></div>"
            + "<script>var $=function(x){return document.getElementById(x)},H=new Date().getHours();"
            + "$('w').textContent=H<5?'Up late?':H<12?'Good morning':H<17?'Good afternoon':'Good evening';"
            + "var Q=[['The only way to do great work is to love what you do.','Steve Jobs'],"
            + "['Talk is cheap. Show me the code.','Linus Torvalds'],"
            + "['The biggest risk is not taking any risk.','Mark Zuckerberg'],"
            + "['Your most unhappy customers are your greatest source of learning.','Bill Gates'],"
            + "['If you are not embarrassed by the first version of your product, you\\u2019ve launched too late.','Reid Hoffman']];"
            + "var i=Math.floor(Math.random()*Q.length);function f(){var q=Q[i++%Q.length];$('t').textContent=q[0];$('n').textContent='\\u2014 '+q[1];$('c').className=''}"
            + "f();setInterval(function(){$('c').className='h';setTimeout(f,800)},30000)</script>";
    }

    void showTabs() {
        String[] names = new String[tabs.size()];
        for (int i = 0; i < names.length; i++) {
            String t = tabs.get(i).getTitle();
            names[i] = (tabs.get(i) == web ? "● " : "") + (t == null || t.isEmpty() ? "New tab" : t);
        }
        new AlertDialog.Builder(this).setTitle("Tabs")
            .setItems(names, (d, i) -> show(tabs.get(i)))
            .setPositiveButton("New tab", (d, i) -> newTab(HOME))
            .setNegativeButton("Close current", (d, i) -> closeTab())
            .show();
    }

    void closeTab() {
        WebView old = web;
        int i = tabs.indexOf(old);
        tabs.remove(i);
        holder.removeAllViews();
        old.destroy();
        if (tabs.isEmpty()) newTab(HOME);
        else show(tabs.get(Math.max(0, i - 1)));
    }

    void showMenu(View anchor) {
        PopupMenu m = new PopupMenu(this, anchor);
        m.getMenu().add("Add bookmark");
        m.getMenu().add("Bookmarks");
        m.getMenu().add("Share page");
        m.setOnMenuItemClickListener(item -> {
            String choice = item.getTitle().toString();
            SharedPreferences marks = getSharedPreferences("bookmarks", MODE_PRIVATE);
            if (web.getUrl() == null) return true;
            if (choice.equals("Add bookmark")) {
                marks.edit().putString(web.getUrl(), String.valueOf(web.getTitle())).apply();
                toast("Bookmarked");
            } else if (choice.equals("Bookmarks")) {
                List<String> urls = new ArrayList<>(marks.getAll().keySet());
                String[] names = new String[urls.size()];
                for (int i = 0; i < names.length; i++) names[i] = marks.getString(urls.get(i), urls.get(i));
                new AlertDialog.Builder(this).setTitle("Bookmarks")
                    .setItems(names, (d, i) -> web.loadUrl(urls.get(i))).show();
            } else {
                Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, web.getUrl());
                startActivity(Intent.createChooser(send, "Share"));
            }
            return true;
        });
        m.show();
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
        else if (tabs.size() > 1) closeTab();
        else super.onBackPressed();
    }
}
