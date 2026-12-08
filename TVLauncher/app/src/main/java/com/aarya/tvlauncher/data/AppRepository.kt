package com.aarya.tvlauncher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.aarya.tvlauncher.model.TvApp

object AppRepository {

    /**
     * Every activity exposed under CATEGORY_LEANBACK_LAUNCHER (TV apps) or
     * CATEGORY_LAUNCHER (regular launcher entries), deduped by component and
     * excluding this launcher itself.
     */
    fun loadTvApps(context: Context): List<TvApp> {
        val pm = context.packageManager
        val queries = listOf(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
        )
        val seen = HashSet<String>()
        val apps = ArrayList<TvApp>()
        for (query in queries) {
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(query, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(query, 0)
            }
            for (info in resolved) {
                val activity = info.activityInfo ?: continue
                if (activity.packageName == context.packageName) continue
                val component = ComponentName(activity.packageName, activity.name)
                if (!seen.add(component.flattenToShortString())) continue
                val label = info.loadLabel(pm)?.toString()
                    ?.takeIf { it.isNotBlank() } ?: activity.packageName
                val icon = activity.loadBanner(pm) ?: info.loadIcon(pm)
                apps += TvApp(label = label, componentName = component, icon = icon)
            }
        }
        return apps.sortedBy { it.label.lowercase() }
    }
}
