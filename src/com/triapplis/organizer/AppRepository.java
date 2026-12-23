package com.triapplis.organizer;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class AppRepository {

    private final Context context;
    private final PackageManager pm;
    private final CategoryManager categoryManager;
    private final Map<String, Drawable> iconCache = new ConcurrentHashMap<>();

    public AppRepository(Context context, CategoryManager categoryManager) {
        this.context = context.getApplicationContext();
        this.pm = this.context.getPackageManager();
        this.categoryManager = categoryManager;
    }

    public List<AppItem> loadInstalledApps() {
        Intent intent = new Intent(Intent.ACTION_MAIN, null);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> resolved = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL);
        String selfPkg = context.getPackageName();

        List<AppItem> items = new ArrayList<>();
        Set<String> seenKeys = new HashSet<>();

        for (ResolveInfo ri : resolved) {
            if (ri.activityInfo == null) continue;
            String pkg = ri.activityInfo.packageName;
            String cls = ri.activityInfo.name;
            if (pkg == null || pkg.equals(selfPkg)) continue;

            String key = pkg + "/" + cls;
            if (!seenKeys.add(key)) continue;

            CharSequence rawLabel = ri.loadLabel(pm);
            String label = rawLabel != null ? rawLabel.toString().trim() : pkg;
            if (label.isEmpty()) label = pkg;

            int sysCat = ApplicationInfo.CATEGORY_UNDEFINED;
            if (ri.activityInfo.applicationInfo != null) {
                sysCat = ri.activityInfo.applicationInfo.category;
            }

            String category = categoryManager.classify(pkg, label, sysCat);
            AppItem item = new AppItem(label, pkg, cls, sysCat, category);

            Drawable cached = iconCache.get(key);
            if (cached == null) {
                try {
                    cached = ri.loadIcon(pm);
                    if (cached != null) {
                        iconCache.put(key, cached);
                    }
                } catch (Throwable ignored) {
                }
            }
            item.icon = cached;
            items.add(item);
        }

        final Collator collator = Collator.getInstance(Locale.FRENCH);
        collator.setStrength(Collator.PRIMARY);
        Collections.sort(items, new Comparator<AppItem>() {
            @Override
            public int compare(AppItem a, AppItem b) {
                int c = collator.compare(a.label, b.label);
                return c != 0 ? c : a.packageName.compareTo(b.packageName);
            }
        });

        return items;
    }

    public void clearIconCache() {
        iconCache.clear();
    }
}
