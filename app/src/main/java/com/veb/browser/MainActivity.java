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
    static final String HOME = "https://www.google.com";
    final List<WebView> tabs = new ArrayList<>();
    WebView web;
    EditText bar;
    ProgressBar progress;
    FrameLayout holder;
    Button tabButton;
    ValueCallback<Uri[]> upload;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = column();
        LinearLayout top = new LinearLayout(this);
        bar = new EditText(this);
        bar.setSingleLine();
        bar.setHint("Search or type URL");
        bar.setSelectAllOnFocus(true);
        bar.setImeOptions(EditorInfo.IME_ACTION_GO);
        bar.setOnEditorActionListener((v, id, e) -> { go(bar.getText().toString()); return true; });
        top.addView(bar, new LinearLayout.LayoutParams(0, -2, 1));
        tabButton = button(top, "1", v -> showTabs(), false);
        button(top, "⋮", this::showMenu, false);
        root.addView(top);
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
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
        else url = HOME + "/search?q=" + Uri.encode(s);
        web.loadUrl(url);
        bar.clearFocus();
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(bar.getWindowToken(), 0);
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
        w.setWebViewClient(new WebViewClient() {
            @Override public void onPageStarted(WebView v, String u, Bitmap icon) {
                if (v == web) bar.setText(u);
            }
            @Override public void doUpdateVisitedHistory(WebView v, String u, boolean reload) {
                if (v == web && !bar.hasFocus()) bar.setText(u);
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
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
        bar.setText(w.getUrl());
        progress.setVisibility(View.INVISIBLE);
        tabButton.setText(String.valueOf(tabs.size()));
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
