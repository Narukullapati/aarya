package com.aarya.tvlauncher.model

import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Drawable

data class TvApp(
    val label: String,
    val componentName: ComponentName,
    val icon: Drawable,
) {
    /** Stable key used for favorites persistence. */
    val key: String get() = componentName.flattenToShortString()

    fun launchIntent(): Intent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
        component = componentName
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
    }
}
