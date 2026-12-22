package com.skarif.kairos.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context

/** Vinyl: the cover as a record sleeve, the record sliding out while it plays. Drawn and kept current by [KairosWidget.push]. */
class KairosVinylWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = KairosWidget.refresh(context)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: android.os.Bundle) = KairosWidget.refresh(context)
}
