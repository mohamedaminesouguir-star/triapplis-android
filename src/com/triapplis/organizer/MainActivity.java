package com.triapplis.organizer;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final String MODE_GROUPED = "__GROUPED__";
    private static final String MODE_ALL_AZ = "__ALL_AZ__";
    private static final int COLUMNS = 4;

    private static final int COLOR_BG = 0xFF000000;
    private static final int COLOR_CARD = 0xFF12151C;
    private static final int COLOR_CARD_BORDER = 0xFF1F2430;
    private static final int COLOR_SURFACE = 0xFF181C26;
    private static final int COLOR_ACCENT = 0xFF3B82F6;
    private static final int COLOR_TEXT = 0xFFF8FAFC;
    private static final int COLOR_TEXT_SUB = 0xFF94A3B8;
    private static final int COLOR_PILL_BG = 0xFF161A23;
    private static final int COLOR_RIPPLE = 0x333B82F6;

    private CategoryManager categoryManager;
    private AppRepository appRepository;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private List<AppItem> allApps = new ArrayList<>();
    private String selectedTab = MODE_GROUPED;
    private String searchQuery = "";

    private LinearLayout rootLayout;
    private TextView subtitleText;
    private LinearLayout categoryTabsContainer;
    private HorizontalScrollView categoryTabsScroll;
    private ListView listView;
    private ProgressBar loadingSpinner;
    private EditText searchInput;
    private TextView clearSearchBtn;
    private CatalogAdapter adapter;

    private boolean receiverRegistered = false;
    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (appRepository != null) {
                appRepository.clearIconCache();
            }
            refreshAppsAsync(false);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        categoryManager = new CategoryManager(this);
        appRepository = new AppRepository(this, categoryManager);

        buildUi();
        registerPackageWatcher();
        refreshAppsAsync(true);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (receiverRegistered) {
            try {
                unregisterReceiver(packageReceiver);
            } catch (IllegalArgumentException ignored) {
            }
            receiverRegistered = false;
        }
        executor.shutdownNow();
    }

    @Override
    public void onBackPressed() {
        if (!searchQuery.isEmpty()) {
            searchInput.setText("");
            hideKeyboard();
            return;
        }
        if (!MODE_GROUPED.equals(selectedTab)) {
            selectedTab = MODE_GROUPED;
            rebuildTabsAndList();
            return;
        }
        super.onBackPressed();
    }

    private void registerPackageWatcher() {
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_REPLACED);
        filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addDataScheme("package");
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(packageReceiver, filter, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(packageReceiver, filter);
        }
        receiverRegistered = true;
    }

    private void buildUi() {
        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setBackgroundColor(COLOR_BG);
        rootLayout.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        // Handle edge-to-edge system bars & keyboard cleanly on Android 15+ and older versions
        rootLayout.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int top;
                int bottom;
                int left;
                int right;
                if (Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets sys = insets.getInsets(
                            WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
                    top = sys.top;
                    bottom = sys.bottom;
                    left = sys.left;
                    right = sys.right;
                } else {
                    top = insets.getSystemWindowInsetTop();
                    bottom = insets.getSystemWindowInsetBottom();
                    left = insets.getSystemWindowInsetLeft();
                    right = insets.getSystemWindowInsetRight();
                }
                v.setPadding(left, top, right, bottom);
                return insets;
            }
        });

        // 1. Header bar
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(12), dp(12), dp(8));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titleColLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleCol.setLayoutParams(titleColLp);

        TextView titleText = new TextView(this);
        titleText.setText("TriApplis");
        titleText.setTextColor(COLOR_TEXT);
        titleText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        titleText.setTypeface(Typeface.DEFAULT_BOLD);
        titleCol.addView(titleText);

        subtitleText = new TextView(this);
        subtitleText.setText("Analyse de vos applications...");
        subtitleText.setTextColor(COLOR_TEXT_SUB);
        subtitleText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        titleCol.addView(subtitleText);

        header.addView(titleCol);

        TextView addCatBtn = makeHeaderIconButton("+");
        addCatBtn.setContentDescription("Nouvelle catégorie");
        addCatBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCreateCategoryDialog(null);
            }
        });
        header.addView(addCatBtn);

        TextView menuBtn = makeHeaderIconButton("\u22EE");
        menuBtn.setContentDescription("Menu");
        LinearLayout.LayoutParams menuLp = (LinearLayout.LayoutParams) menuBtn.getLayoutParams();
        menuLp.leftMargin = dp(8);
        menuBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMainMenu(v);
            }
        });
        header.addView(menuBtn);

        rootLayout.addView(header);

        // 2. Category tabs bar
        categoryTabsScroll = new HorizontalScrollView(this);
        categoryTabsScroll.setHorizontalScrollBarEnabled(false);
        categoryTabsScroll.setClipToPadding(false);
        categoryTabsScroll.setPadding(dp(12), dp(4), dp(12), dp(8));

        categoryTabsContainer = new LinearLayout(this);
        categoryTabsContainer.setOrientation(LinearLayout.HORIZONTAL);
        categoryTabsContainer.setGravity(Gravity.CENTER_VERTICAL);
        categoryTabsScroll.addView(categoryTabsContainer);

        rootLayout.addView(categoryTabsScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 3. Center container (loading spinner + ListView)
        LinearLayout centerBox = new LinearLayout(this);
        centerBox.setOrientation(LinearLayout.VERTICAL);
        centerBox.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams centerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);

        loadingSpinner = new ProgressBar(this);
        loadingSpinner.setIndeterminate(true);
        LinearLayout.LayoutParams spinLp = new LinearLayout.LayoutParams(dp(40), dp(40));
        centerBox.addView(loadingSpinner, spinLp);

        listView = new ListView(this);
        listView.setDivider(null);
        listView.setDividerHeight(0);
        listView.setSelector(android.R.color.transparent);
        listView.setCacheColorHint(Color.TRANSPARENT);
        listView.setClipToPadding(false);
        listView.setPadding(dp(12), dp(4), dp(12), dp(12));
        listView.setVisibility(View.GONE);
        adapter = new CatalogAdapter();
        listView.setAdapter(adapter);

        centerBox.addView(listView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        rootLayout.addView(centerBox, centerLp);

        // 4. Bottom search bar (ergonomic Xiaomi-style placement)
        LinearLayout searchWrapper = new LinearLayout(this);
        searchWrapper.setOrientation(LinearLayout.HORIZONTAL);
        searchWrapper.setPadding(dp(14), dp(6), dp(14), dp(10));
        searchWrapper.setBackgroundColor(COLOR_BG);

        LinearLayout searchPill = new LinearLayout(this);
        searchPill.setOrientation(LinearLayout.HORIZONTAL);
        searchPill.setGravity(Gravity.CENTER_VERTICAL);
        searchPill.setPadding(dp(14), dp(4), dp(10), dp(4));
        searchPill.setBackground(makeRoundedRect(COLOR_SURFACE, COLOR_CARD_BORDER, dp(24), dp(1)));

        TextView searchIcon = new TextView(this);
        searchIcon.setText("\uD83D\uDD0D");
        searchIcon.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        searchIcon.setPadding(0, 0, dp(8), 0);
        searchPill.addView(searchIcon);

        searchInput = new EditText(this);
        searchInput.setHint("Rechercher une application ou catégorie...");
        searchInput.setHintTextColor(COLOR_TEXT_SUB);
        searchInput.setTextColor(COLOR_TEXT);
        searchInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        searchInput.setBackground(null);
        searchInput.setSingleLine(true);
        searchInput.setPadding(0, dp(8), 0, dp(8));
        searchInput.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s == null ? "" : s.toString().trim();
                clearSearchBtn.setVisibility(searchQuery.isEmpty() ? View.GONE : View.VISIBLE);
                rebuildListOnly();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
        searchPill.addView(searchInput);

        clearSearchBtn = new TextView(this);
        clearSearchBtn.setText("\u2715");
        clearSearchBtn.setTextColor(COLOR_TEXT_SUB);
        clearSearchBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        clearSearchBtn.setPadding(dp(10), dp(6), dp(8), dp(6));
        clearSearchBtn.setVisibility(View.GONE);
        clearSearchBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                searchInput.setText("");
                hideKeyboard();
            }
        });
        searchPill.addView(clearSearchBtn);

        searchWrapper.addView(searchPill, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        rootLayout.addView(searchWrapper, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(rootLayout);
    }

    private TextView makeHeaderIconButton(String symbol) {
        TextView btn = new TextView(this);
        btn.setText(symbol);
        btn.setTextColor(COLOR_TEXT);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setBackground(makeRippleRounded(COLOR_SURFACE, COLOR_CARD_BORDER, dp(19), dp(1)));
        btn.setLayoutParams(new LinearLayout.LayoutParams(dp(38), dp(38)));
        return btn;
    }

    private void refreshAppsAsync(final boolean showSpinner) {
        if (showSpinner) {
            loadingSpinner.setVisibility(View.VISIBLE);
            listView.setVisibility(View.GONE);
        }
        executor.execute(new Runnable() {
            @Override
            public void run() {
                final List<AppItem> loaded = appRepository.loadInstalledApps();
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        allApps = loaded;
                        loadingSpinner.setVisibility(View.GONE);
                        listView.setVisibility(View.VISIBLE);
                        rebuildTabsAndList();
                    }
                });
            }
        });
    }

    private Map<String, List<AppItem>> groupByCategory(List<AppItem> apps) {
        Map<String, List<AppItem>> grouped = new LinkedHashMap<>();
        for (String cat : categoryManager.getAllCategories()) {
            grouped.put(cat, new ArrayList<AppItem>());
        }
        for (AppItem app : apps) {
            String cat = app.category;
            List<AppItem> bucket = grouped.get(cat);
            if (bucket == null) {
                bucket = new ArrayList<>();
                grouped.put(cat, bucket);
            }
            bucket.add(app);
        }
        // Remove empty categories from display
        Map<String, List<AppItem>> nonEmpty = new LinkedHashMap<>();
        for (Map.Entry<String, List<AppItem>> entry : grouped.entrySet()) {
            if (!entry.getValue().isEmpty()) {
                nonEmpty.put(entry.getKey(), entry.getValue());
            }
        }
        return nonEmpty;
    }

    private void rebuildTabsAndList() {
        Map<String, List<AppItem>> grouped = groupByCategory(allApps);

        if (!MODE_GROUPED.equals(selectedTab) && !MODE_ALL_AZ.equals(selectedTab)
                && !grouped.containsKey(selectedTab)) {
            selectedTab = MODE_GROUPED;
        }

        int totalCount = allApps.size();
        int catCount = grouped.size();
        subtitleText.setText(totalCount + " applis \u2022 " + catCount + " catégories \u2022 Appui long pour déplacer");

        categoryTabsContainer.removeAllViews();
        addTabPill(MODE_GROUPED, "Par catégorie", -1);
        addTabPill(MODE_ALL_AZ, "A\u2013Z", totalCount);

        for (Map.Entry<String, List<AppItem>> entry : grouped.entrySet()) {
            String cat = entry.getKey();
            String label = CategoryManager.getEmoji(cat) + " " + cat;
            addTabPill(cat, label, entry.getValue().size());
        }

        rebuildListOnly();
    }

    private void addTabPill(final String tabId, String label, int count) {
        boolean active = tabId.equals(selectedTab);
        TextView pill = new TextView(this);
        String text = count >= 0 ? (label + " (" + count + ")") : label;
        pill.setText(text);
        pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        pill.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        pill.setTextColor(active ? Color.WHITE : 0xFFCBD5E1);
        pill.setPadding(dp(14), dp(8), dp(14), dp(8));

        int bgColor = active ? COLOR_ACCENT : COLOR_PILL_BG;
        int strokeColor = active ? COLOR_ACCENT : COLOR_CARD_BORDER;
        pill.setBackground(makeRippleRounded(bgColor, strokeColor, dp(20), dp(1)));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(8);
        pill.setLayoutParams(lp);

        pill.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectedTab = tabId;
                rebuildTabsAndList();
                listView.setSelection(0);
            }
        });

        categoryTabsContainer.addView(pill);
    }

    private void rebuildListOnly() {
        List<RowModel> rows = new ArrayList<>();
        String qNorm = CategoryManager.normalize(searchQuery);

        // Search mode overrides tabs to search across everything instantly
        if (!qNorm.isEmpty()) {
            List<AppItem> matches = new ArrayList<>();
            for (AppItem app : allApps) {
                if (CategoryManager.normalize(app.label).contains(qNorm)
                        || CategoryManager.normalize(app.category).contains(qNorm)
                        || app.packageName.toLowerCase().contains(qNorm)) {
                    matches.add(app);
                }
            }
            if (matches.isEmpty()) {
                rows.add(RowModel.empty("Aucune application trouvée pour « " + searchQuery + " »"));
            } else {
                addSection(rows, "\uD83D\uDD0D", "Résultats", COLOR_ACCENT, matches);
            }
            adapter.setRows(rows);
            return;
        }

        // Favorites section (shown at top in grouped view when user pinned apps)
        if (MODE_GROUPED.equals(selectedTab)) {
            List<AppItem> favApps = getFavoriteAppItems();
            if (!favApps.isEmpty()) {
                addSection(rows, "\u2B50", "Favoris", 0xFFFACC15, favApps);
            }

            Map<String, List<AppItem>> grouped = groupByCategory(allApps);
            if (grouped.isEmpty()) {
                rows.add(RowModel.empty("Aucune application détectée."));
            } else {
                for (Map.Entry<String, List<AppItem>> entry : grouped.entrySet()) {
                    String cat = entry.getKey();
                    addSection(rows, CategoryManager.getEmoji(cat), cat,
                            CategoryManager.getAccentColor(cat), entry.getValue());
                }
            }
        } else if (MODE_ALL_AZ.equals(selectedTab)) {
            if (allApps.isEmpty()) {
                rows.add(RowModel.empty("Aucune application détectée."));
            } else {
                addSection(rows, "\uD83D\uDD24", "Toutes les applications (A\u2013Z)", COLOR_ACCENT, allApps);
            }
        } else {
            List<AppItem> filtered = new ArrayList<>();
            for (AppItem app : allApps) {
                if (selectedTab.equals(app.category)) {
                    filtered.add(app);
                }
            }
            if (filtered.isEmpty()) {
                rows.add(RowModel.empty("Aucune application dans cette catégorie."));
            } else {
                addSection(rows, CategoryManager.getEmoji(selectedTab), selectedTab,
                        CategoryManager.getAccentColor(selectedTab), filtered);
            }
        }

        adapter.setRows(rows);
    }

    private List<AppItem> getFavoriteAppItems() {
        List<String> favPkgs = categoryManager.getFavoritePackages();
        List<AppItem> result = new ArrayList<>();
        if (favPkgs.isEmpty()) return result;
        for (String pkg : favPkgs) {
            for (AppItem item : allApps) {
                if (pkg.equals(item.packageName)) {
                    result.add(item);
                    break;
                }
            }
        }
        return result;
    }

    private void addSection(List<RowModel> rows, String emoji, String title, int accentColor, List<AppItem> items) {
        rows.add(RowModel.header(emoji, title, items.size(), accentColor));
        for (int i = 0; i < items.size(); i += COLUMNS) {
            int end = Math.min(i + COLUMNS, items.size());
            List<AppItem> slice = items.subList(i, end);
            boolean isLast = (end >= items.size());
            rows.add(RowModel.appRow(new ArrayList<>(slice), isLast));
        }
    }

    private void launchApp(AppItem item) {
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_LAUNCHER);
            intent.setComponent(new ComponentName(item.packageName, item.activityName));
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            startActivity(intent);
        } catch (Throwable t) {
            try {
                Intent fallback = getPackageManager().getLaunchIntentForPackage(item.packageName);
                if (fallback != null) {
                    fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(fallback);
                    return;
                }
            } catch (Throwable ignored) {
            }
            Toast.makeText(this, "Impossible d'ouvrir " + item.label, Toast.LENGTH_SHORT).show();
        }
    }

    private void showAppActionsDialog(final AppItem item) {
        final boolean isFav = categoryManager.isFavorite(item.packageName);
        String[] actions = new String[] {
                isFav ? "\u2605 Retirer des favoris" : "\u2B50 Épingler en favori",
                "\uD83D\uDCC1 Déplacer vers une autre catégorie",
                "\u2139\uFE0F Infos de l'application"
        };

        new AlertDialog.Builder(this)
                .setTitle(item.label + " (" + item.category + ")")
                .setItems(actions, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            boolean nowFav = categoryManager.toggleFavorite(item.packageName);
                            Toast.makeText(MainActivity.this,
                                    nowFav ? (item.label + " ajouté aux favoris")
                                            : (item.label + " retiré des favoris"),
                                    Toast.LENGTH_SHORT).show();
                            rebuildListOnly();
                        } else if (which == 1) {
                            showMoveCategoryDialog(item);
                        } else if (which == 2) {
                            openAppInfo(item.packageName);
                        }
                    }
                })
                .show();
    }

    private void showMoveCategoryDialog(final AppItem item) {
        final List<String> categories = categoryManager.getAllCategories();
        String[] labels = new String[categories.size() + 1];
        for (int i = 0; i < categories.size(); i++) {
            String cat = categories.get(i);
            String mark = cat.equals(item.category) ? "  \u2713" : "";
            labels[i] = CategoryManager.getEmoji(cat) + " " + cat + mark;
        }
        labels[categories.size()] = "\u2795 Créer une nouvelle catégorie...";

        new AlertDialog.Builder(this)
                .setTitle("Déplacer « " + item.label + " » vers :")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == categories.size()) {
                            showCreateCategoryDialog(item);
                        } else {
                            String chosen = categories.get(which);
                            categoryManager.setManualCategory(item.packageName, chosen);
                            item.category = chosen;
                            Toast.makeText(MainActivity.this,
                                    item.label + " \u2192 " + chosen,
                                    Toast.LENGTH_SHORT).show();
                            rebuildTabsAndList();
                        }
                    }
                })
                .show();
    }

    private void showCreateCategoryDialog(final AppItem appToMove) {
        final EditText input = new EditText(this);
        input.setHint("Ex. Études, Maison, Pro...");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setTextColor(COLOR_TEXT);
        input.setHintTextColor(COLOR_TEXT_SUB);
        int pad = dp(18);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(pad, dp(8), pad, dp(4));
        box.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(this)
                .setTitle("Nouvelle catégorie")
                .setView(box)
                .setPositiveButton("Créer", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String name = input.getText().toString().trim();
                        if (name.isEmpty()) return;
                        boolean added = categoryManager.addCustomCategory(name);
                        if (!added) {
                            Toast.makeText(MainActivity.this, "Cette catégorie existe déjà.", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        if (appToMove != null) {
                            categoryManager.setManualCategory(appToMove.packageName, name);
                            appToMove.category = name;
                            Toast.makeText(MainActivity.this,
                                    appToMove.label + " \u2192 " + name,
                                    Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(MainActivity.this,
                                    "Catégorie « " + name + " » créée (appui long sur une appli pour l'y déplacer).",
                                    Toast.LENGTH_LONG).show();
                        }
                        rebuildTabsAndList();
                    }
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    private void showMainMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 1, 0, "\uD83C\uDFE0 Définir comme écran d'accueil");
        popup.getMenu().add(0, 2, 1, "\uD83D\uDD04 Actualiser la liste");
        popup.getMenu().add(0, 3, 2, "\uD83D\uDCC2 Gérer mes catégories");
        popup.getMenu().add(0, 4, 3, "\u267B\uFE0F Réinitialiser le classement auto");

        popup.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(android.view.MenuItem item) {
                switch (item.getItemId()) {
                    case 1:
                        openDefaultLauncherSettings();
                        return true;
                    case 2:
                        appRepository.clearIconCache();
                        refreshAppsAsync(false);
                        Toast.makeText(MainActivity.this, "Liste actualisée", Toast.LENGTH_SHORT).show();
                        return true;
                    case 3:
                        showManageCustomCategoriesDialog();
                        return true;
                    case 4:
                        confirmResetOverrides();
                        return true;
                    default:
                        return false;
                }
            }
        });
        popup.show();
    }

    private void showManageCustomCategoriesDialog() {
        final List<String> customs = categoryManager.getCustomCategories();
        if (customs.isEmpty()) {
            Toast.makeText(this, "Aucune catégorie personnalisée. Utilisez + pour en créer une.", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] names = customs.toArray(new String[0]);
        new AlertDialog.Builder(this)
                .setTitle("Supprimer une catégorie personnalisée")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String target = customs.get(which);
                        categoryManager.deleteCustomCategory(target);
                        refreshAppsAsync(false);
                        Toast.makeText(MainActivity.this, "Catégorie « " + target + " » supprimée", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Fermer", null)
                .show();
    }

    private void confirmResetOverrides() {
        new AlertDialog.Builder(this)
                .setTitle("Réinitialiser le classement ?")
                .setMessage("Toutes les applications déplacées manuellement reviendront dans leur catégorie automatique.")
                .setPositiveButton("Réinitialiser", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        categoryManager.resetManualOverrides();
                        refreshAppsAsync(false);
                        Toast.makeText(MainActivity.this, "Classement automatique rétabli", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Annuler", null)
                .show();
    }

    private void openDefaultLauncherSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        } catch (ActivityNotFoundException e1) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS));
            } catch (ActivityNotFoundException e2) {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            }
        }
    }

    private void openAppInfo(String packageName) {
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.parse("package:" + packageName));
            startActivity(intent);
        } catch (ActivityNotFoundException ignored) {
        }
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null && searchInput != null) {
            imm.hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable makeRoundedRect(int fillColor, int strokeColor, float radius, int strokeWidth) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadius(radius);
        if (strokeWidth > 0) {
            d.setStroke(strokeWidth, strokeColor);
        }
        return d;
    }

    private RippleDrawable makeRippleRounded(int fillColor, int strokeColor, float radius, int strokeWidth) {
        GradientDrawable content = makeRoundedRect(fillColor, strokeColor, radius, strokeWidth);
        return new RippleDrawable(ColorStateList.valueOf(COLOR_RIPPLE), content, null);
    }

    private GradientDrawable makeCardPartBackground(boolean topRounded, boolean bottomRounded) {
        float r = dp(18);
        float top = topRounded ? r : 0f;
        float bot = bottomRounded ? r : 0f;
        GradientDrawable d = new GradientDrawable();
        d.setColor(COLOR_CARD);
        d.setCornerRadii(new float[] {top, top, top, top, bot, bot, bot, bot});
        return d;
    }

    // ---- ListView Row Models & Recycled Adapter ----

    private static class RowModel {
        static final int TYPE_HEADER = 0;
        static final int TYPE_APP_ROW = 1;
        static final int TYPE_EMPTY = 2;

        final int type;
        String emoji;
        String title;
        int count;
        int accentColor;
        List<AppItem> apps;
        boolean isLastRowInSection;

        private RowModel(int type) {
            this.type = type;
        }

        static RowModel header(String emoji, String title, int count, int accentColor) {
            RowModel m = new RowModel(TYPE_HEADER);
            m.emoji = emoji;
            m.title = title;
            m.count = count;
            m.accentColor = accentColor;
            return m;
        }

        static RowModel appRow(List<AppItem> apps, boolean isLast) {
            RowModel m = new RowModel(TYPE_APP_ROW);
            m.apps = apps;
            m.isLastRowInSection = isLast;
            return m;
        }

        static RowModel empty(String message) {
            RowModel m = new RowModel(TYPE_EMPTY);
            m.title = message;
            return m;
        }
    }

    private class CatalogAdapter extends BaseAdapter {
        private List<RowModel> rows = new ArrayList<>();

        void setRows(List<RowModel> newRows) {
            this.rows = newRows;
            notifyDataSetChanged();
        }

        @Override
        public int getCount() {
            return rows.size();
        }

        @Override
        public RowModel getItem(int position) {
            return rows.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public int getViewTypeCount() {
            return 3;
        }

        @Override
        public int getItemViewType(int position) {
            return rows.get(position).type;
        }

        @Override
        public boolean isEnabled(int position) {
            return false;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            RowModel row = rows.get(position);
            if (row.type == RowModel.TYPE_HEADER) {
                return bindHeaderView(row, convertView);
            } else if (row.type == RowModel.TYPE_APP_ROW) {
                return bindAppRowView(row, convertView);
            } else {
                return bindEmptyView(row, convertView);
            }
        }

        private View bindHeaderView(RowModel row, View convertView) {
            HeaderHolder holder;
            if (convertView == null) {
                LinearLayout outer = new LinearLayout(MainActivity.this);
                outer.setOrientation(LinearLayout.VERTICAL);
                outer.setPadding(0, dp(10), 0, 0);

                LinearLayout cardTop = new LinearLayout(MainActivity.this);
                cardTop.setOrientation(LinearLayout.HORIZONTAL);
                cardTop.setGravity(Gravity.CENTER_VERTICAL);
                cardTop.setPadding(dp(14), dp(12), dp(14), dp(8));
                cardTop.setBackground(makeCardPartBackground(true, false));

                View dot = new View(MainActivity.this);
                LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(4), dp(18));
                dotLp.rightMargin = dp(10);
                cardTop.addView(dot, dotLp);

                TextView title = new TextView(MainActivity.this);
                title.setTextColor(COLOR_TEXT);
                title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
                title.setTypeface(Typeface.DEFAULT_BOLD);
                title.setLayoutParams(new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                cardTop.addView(title);

                TextView badge = new TextView(MainActivity.this);
                badge.setTextColor(COLOR_TEXT_SUB);
                badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                badge.setPadding(dp(9), dp(3), dp(9), dp(3));
                badge.setBackground(makeRoundedRect(COLOR_SURFACE, COLOR_CARD_BORDER, dp(10), dp(1)));
                cardTop.addView(badge);

                outer.addView(cardTop, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                holder = new HeaderHolder(dot, title, badge);
                outer.setTag(holder);
                convertView = outer;
            } else {
                holder = (HeaderHolder) convertView.getTag();
            }

            holder.dot.setBackground(makeRoundedRect(row.accentColor, 0, dp(2), 0));
            holder.title.setText(row.emoji + "  " + row.title);
            holder.badge.setText(String.valueOf(row.count));
            return convertView;
        }

        private View bindAppRowView(RowModel row, View convertView) {
            AppRowHolder holder;
            if (convertView == null) {
                LinearLayout outer = new LinearLayout(MainActivity.this);
                outer.setOrientation(LinearLayout.VERTICAL);

                LinearLayout rowBox = new LinearLayout(MainActivity.this);
                rowBox.setOrientation(LinearLayout.HORIZONTAL);
                rowBox.setPadding(dp(6), dp(4), dp(6), dp(6));

                CellHolder[] cells = new CellHolder[COLUMNS];
                for (int i = 0; i < COLUMNS; i++) {
                    LinearLayout cell = new LinearLayout(MainActivity.this);
                    cell.setOrientation(LinearLayout.VERTICAL);
                    cell.setGravity(Gravity.CENTER_HORIZONTAL);
                    cell.setPadding(dp(4), dp(8), dp(4), dp(8));
                    cell.setBackground(makeRippleRounded(Color.TRANSPARENT, 0, dp(12), 0));
                    cell.setLayoutParams(new LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    ImageView icon = new ImageView(MainActivity.this);
                    icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    cell.addView(icon, new LinearLayout.LayoutParams(dp(46), dp(46)));

                    TextView label = new TextView(MainActivity.this);
                    label.setTextColor(0xFFE2E8F0);
                    label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                    label.setGravity(Gravity.CENTER_HORIZONTAL);
                    label.setMaxLines(2);
                    label.setEllipsize(TextUtils.TruncateAt.END);
                    LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    labelLp.topMargin = dp(6);
                    cell.addView(label, labelLp);

                    rowBox.addView(cell);
                    cells[i] = new CellHolder(cell, icon, label);
                }

                outer.addView(rowBox, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                holder = new AppRowHolder(outer, rowBox, cells);
                outer.setTag(holder);
                convertView = outer;
            } else {
                holder = (AppRowHolder) convertView.getTag();
            }

            holder.rowBox.setBackground(makeCardPartBackground(false, row.isLastRowInSection));
            holder.rowBox.setPadding(dp(6), dp(4), dp(6), row.isLastRowInSection ? dp(12) : dp(4));
            holder.outer.setPadding(0, 0, 0, row.isLastRowInSection ? dp(4) : 0);

            for (int i = 0; i < COLUMNS; i++) {
                CellHolder cell = holder.cells[i];
                if (i < row.apps.size()) {
                    final AppItem item = row.apps.get(i);
                    cell.root.setVisibility(View.VISIBLE);
                    cell.label.setText(item.label);
                    if (item.icon != null) {
                        cell.icon.setImageDrawable(item.icon);
                    } else {
                        cell.icon.setImageResource(android.R.drawable.sym_def_app_icon);
                    }
                    cell.root.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            launchApp(item);
                        }
                    });
                    cell.root.setOnLongClickListener(new View.OnLongClickListener() {
                        @Override
                        public boolean onLongClick(View v) {
                            showAppActionsDialog(item);
                            return true;
                        }
                    });
                } else {
                    cell.root.setVisibility(View.INVISIBLE);
                    cell.root.setOnClickListener(null);
                    cell.root.setOnLongClickListener(null);
                }
            }
            return convertView;
        }

        private View bindEmptyView(RowModel row, View convertView) {
            TextView tv;
            if (convertView == null) {
                tv = new TextView(MainActivity.this);
                tv.setTextColor(COLOR_TEXT_SUB);
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
                tv.setGravity(Gravity.CENTER);
                tv.setPadding(dp(24), dp(48), dp(24), dp(48));
            } else {
                tv = (TextView) convertView;
            }
            tv.setText(row.title);
            return tv;
        }
    }

    private static class HeaderHolder {
        final View dot;
        final TextView title;
        final TextView badge;

        HeaderHolder(View dot, TextView title, TextView badge) {
            this.dot = dot;
            this.title = title;
            this.badge = badge;
        }
    }

    private static class CellHolder {
        final LinearLayout root;
        final ImageView icon;
        final TextView label;

        CellHolder(LinearLayout root, ImageView icon, TextView label) {
            this.root = root;
            this.icon = icon;
            this.label = label;
        }
    }

    private static class AppRowHolder {
        final LinearLayout outer;
        final LinearLayout rowBox;
        final CellHolder[] cells;

        AppRowHolder(LinearLayout outer, LinearLayout rowBox, CellHolder[] cells) {
            this.outer = outer;
            this.rowBox = rowBox;
            this.cells = cells;
        }
    }
}
