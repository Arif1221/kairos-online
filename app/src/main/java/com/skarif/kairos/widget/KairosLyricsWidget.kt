package com.skarif.kairos.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context

/** Lyrics: the line being sung. Drawn by [KairosWidget.push]; its lines come from [KairosWidget.pushLyrics]. */
class KairosLyricsWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = KairosWidget.refresh(context)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: android.os.Bundle) = KairosWidget.refresh(context)
}
