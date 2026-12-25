package com.ggd.online.browser;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;

public class MainActivity extends Activity {
    private EditText addressBar;
    private FrameLayout webContainer;
    private final ArrayList<WebView> tabs = new ArrayList<>();
    private int currentTab = -1;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        prefs = getSharedPreferences("gg_browser", MODE_PRIVATE);
        addressBar = findViewById(R.id.address_bar);
        webContainer = findViewById(R.id.web_container);

        findViewById(R.id.go_button).setOnClickListener(v -> navigateFromBar());
        addressBar.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO ||
                (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                navigateFromBar();
                return true;
            }
            return false;
        });
        findViewById(R.id.back_button).setOnClickListener(v -> {
            WebView web = currentWebView();
            if (web != null && web.canGoBack()) web.goBack();
        });
        findViewById(R.id.forward_button).setOnClickListener(v -> {
            WebView web = currentWebView();
            if (web != null && web.canGoForward()) web.goForward();
        });
        findViewById(R.id.reload_button).setOnClickListener(v -> {
            WebView web = currentWebView();
            if (web != null) web.reload();
        });
        findViewById(R.id.new_tab_button).setOnClickListener(v -> createTab("https://www.google.com"));
        findViewById(R.id.bookmark_button).setOnClickListener(v -> saveBookmark());
        findViewById(R.id.menu_button).setOnClickListener(this::showMenu);

        createTab("https://www.google.com");
    }

    private WebView currentWebView() {
        if (currentTab < 0 || currentTab >= tabs.size()) return null;
        return tabs.get(currentTab);
    }

    private void createTab(String url) {
        WebView web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setLoadWithOverviewMode(true);
        web.getSettings().setUseWideViewPort(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageStarted(WebView view, String url, Bitmap favicon) {
                if (view == currentWebView()) addressBar.setText(url);
            }
            @Override public void onPageFinished(WebView view, String url) {
                if (view == currentWebView()) addressBar.setText(url);
                if (view == currentWebView()) addHistory(url);
            }
        });
        web.setWebChromeClient(new WebChromeClient());
        tabs.add(web);
        currentTab = tabs.size() - 1;
        webContainer.removeAllViews();
        webContainer.addView(web, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        web.loadUrl(url);
        updateTitle();
    }

    private void switchTab(int index) {
        if (index < 0 || index >= tabs.size()) return;
        currentTab = index;
        webContainer.removeAllViews();
        webContainer.addView(tabs.get(index), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        String url = tabs.get(index).getUrl();
        addressBar.setText(url == null ? "" : url);
        updateTitle();
    }

    private void navigateFromBar() {
        String text = addressBar.getText().toString().trim();
        if (text.isEmpty()) return;
        String url;
        if (text.matches("(?i)^[a-z][a-z0-9+.-]*://.*")) {
            url = text;
        } else if (text.contains(".") && !text.contains(" ")) {
            url = "https://" + text;
        } else {
            url = "https://www.google.com/search?q=" + android.net.Uri.encode(text);
        }
        WebView web = currentWebView();
        if (web != null) web.loadUrl(url);
    }

    private void saveBookmark() {
        WebView web = currentWebView();
        if (web == null || web.getUrl() == null) return;
        Set<String> saved = new LinkedHashSet<>(prefs.getStringSet("bookmarks", new LinkedHashSet<>()));
        saved.add(web.getUrl());
        prefs.edit().putStringSet("bookmarks", saved).apply();
        Toast.makeText(this, "Закладка сохранена", Toast.LENGTH_SHORT).show();
    }

    private void addHistory(String url) {
        if (url == null || url.startsWith("about:")) return;
        Set<String> saved = new LinkedHashSet<>(prefs.getStringSet("history", new LinkedHashSet<>()));
        saved.add(url);
        while (saved.size() > 200) {
            String first = saved.iterator().next();
            saved.remove(first);
        }
        prefs.edit().putStringSet("history", saved).apply();
    }

    private void showMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add("Вкладки (" + tabs.size() + ")").setOnMenuItemClickListener(item -> {
            String[] labels = new String[tabs.size()];
            for (int i = 0; i < tabs.size(); i++) labels[i] = (i + 1) + ". " + tabs.get(i).getTitle();
            new AlertDialog.Builder(this).setTitle("Открытые вкладки")
                    .setItems(labels, (dialog, which) -> switchTab(which)).setPositiveButton("Закрыть", null).show();
            return true;
        });
        menu.getMenu().add("Закладки").setOnMenuItemClickListener(item -> showSavedList("bookmarks", "Закладки"));
        menu.getMenu().add("История").setOnMenuItemClickListener(item -> showSavedList("history", "История"));
        menu.show();
    }

    private boolean showSavedList(String key, String title) {
        Set<String> values = prefs.getStringSet(key, new LinkedHashSet<>());
        ArrayList<String> items = new ArrayList<>(values);
        if (items.isEmpty()) {
            Toast.makeText(this, "Список пуст", Toast.LENGTH_SHORT).show();
            return true;
        }
        String[] labels = items.toArray(new String[0]);
        new AlertDialog.Builder(this).setTitle(title).setItems(labels, (dialog, which) -> {
            WebView web = currentWebView();
            if (web != null) web.loadUrl(items.get(which));
        }).setNegativeButton("Закрыть", null).show();
        return true;
    }

    private void updateTitle() {
        setTitle("GG Браузер · " + tabs.size());
    }

    @Override
    public void onBackPressed() {
        WebView web = currentWebView();
        if (web != null && web.canGoBack()) web.goBack();
        else if (tabs.size() > 1) {
            webContainer.removeView(web);
            tabs.remove(currentTab);
            switchTab(Math.max(0, currentTab - 1));
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        for (WebView web : tabs) {
            web.stopLoading();
            web.destroy();
        }
        tabs.clear();
        super.onDestroy();
    }
}
