package com.triapplis.organizer;

import android.graphics.drawable.Drawable;

public class AppItem {
    public final String label;
    public final String packageName;
    public final String activityName;
    public final int systemCategory;
    public String category;
    public volatile Drawable icon;

    public AppItem(String label, String packageName, String activityName, int systemCategory, String category) {
        this.label = label;
        this.packageName = packageName;
        this.activityName = activityName;
        this.systemCategory = systemCategory;
        this.category = category;
    }

    public String getKey() {
        return packageName + "/" + activityName;
    }
}
