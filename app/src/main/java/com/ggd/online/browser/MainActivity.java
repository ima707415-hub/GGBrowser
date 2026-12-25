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
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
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
    private LinearLayout topBar;
    private LinearLayout controlsBar;
    private int browserColor = Color.parseColor("#4568DC");

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        prefs = getSharedPreferences("gg_browser", MODE_PRIVATE);
        addressBar = findViewById(R.id.address_bar);
        webContainer = findViewById(R.id.web_container);
        topBar = findViewById(R.id.top_bar);
        controlsBar = findViewById(R.id.controls_bar);
        browserColor = Color.parseColor(prefs.getString("browser_color", "#4568DC"));
        applyBrowserColor();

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

                // На главной странице Google скрываем встроенное поле поиска:
                // поиск GG Браузера выполняется через адресную строку.
                if (url != null && url.matches("https?://(www\\.)?google\\.[^/]+/?([?#].*)?")) {
                    view.evaluateJavascript(
                            "(function(){var s=document.createElement('style');" +
                            "s.textContent='form[role=\\\"search\\\"]{display:none!important}';" +
                            "document.head.appendChild(s);})();",
                            null
                    );
                }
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
        menu.getMenu().add("Настройки").setOnMenuItemClickListener(item -> { showSettings(); return true; });
        menu.show();
    }


    private void showSettings() {
        String[] choices = {"Синий", "Фиолетовый", "Зелёный", "Красный", "Оранжевый", "Бирюзовый", "Розовый", "Свой цвет…"};
        int[] colors = {
                Color.parseColor("#4568DC"), Color.parseColor("#7B4DFF"),
                Color.parseColor("#168B55"), Color.parseColor("#D94343"),
                Color.parseColor("#E88722"), Color.parseColor("#008C95"),
                Color.parseColor("#D64F91")
        };
        new AlertDialog.Builder(this).setTitle("Настройки · Цвет браузера")
                .setItems(choices, (dialog, which) -> {
                    if (which == choices.length - 1) showCustomColorDialog();
                    else saveBrowserColor(colors[which]);
                }).setNegativeButton("Закрыть", null).show();
    }

    private void showCustomColorDialog() {
        EditText colorInput = new EditText(this);
        colorInput.setSingleLine(true);
        colorInput.setHint("#RRGGBB, например #3366CC");
        colorInput.setText(String.format("#%06X", 0xFFFFFF & browserColor));
        colorInput.setSelection(colorInput.getText().length());
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(pad, pad, pad, pad);
        box.addView(colorInput, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        new AlertDialog.Builder(this).setTitle("Свой цвет")
                .setMessage("Введи HEX-код цвета:")
                .setView(box)
                .setPositiveButton("Применить", (dialog, which) -> {
                    String value = colorInput.getText().toString().trim();
                    if (!value.matches("^#?[0-9a-fA-F]{6}$")) {
                        Toast.makeText(this, "Нужен HEX-код из 6 символов, например #12ABEF", Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (!value.startsWith("#")) value = "#" + value;
                    try {
                        saveBrowserColor(Color.parseColor(value));
                    } catch (IllegalArgumentException ex) {
                        Toast.makeText(this, "Некорректный цвет", Toast.LENGTH_SHORT).show();
                    }
                }).setNegativeButton("Отмена", null).show();
    }

    private void saveBrowserColor(int color) {
        browserColor = color;
        prefs.edit().putString("browser_color", String.format("#%06X", 0xFFFFFF & color)).apply();
        applyBrowserColor();
        Toast.makeText(this, "Цвет браузера сохранён", Toast.LENGTH_SHORT).show();
    }

    private void applyBrowserColor() {
        if (topBar == null || controlsBar == null) return;
        topBar.setBackgroundColor(browserColor);
        controlsBar.setBackgroundColor(browserColor);
        GradientDrawable addressBackground = new GradientDrawable();
        addressBackground.setColor(Color.WHITE);
        addressBackground.setCornerRadius(12 * getResources().getDisplayMetrics().density);
        addressBar.setBackground(addressBackground);
        addressBar.setTextColor(Color.BLACK);
        addressBar.setHintTextColor(Color.DKGRAY);
        getWindow().setStatusBarColor(darkenColor(browserColor));
        getWindow().setNavigationBarColor(darkenColor(browserColor));
        getWindow().getDecorView().setSystemUiVisibility(0);
    }

    private int darkenColor(int color) {
        return Color.rgb((int)(Color.red(color) * 0.72),
                (int)(Color.green(color) * 0.72), (int)(Color.blue(color) * 0.72));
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
