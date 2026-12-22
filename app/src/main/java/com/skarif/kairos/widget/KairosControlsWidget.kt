package com.skarif.kairos.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context

/** Music Controls: the transport buttons, as many as fit. Drawn and kept current by [KairosWidget.push]. */
class KairosControlsWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = KairosWidget.refresh(context)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: android.os.Bundle) = KairosWidget.refresh(context)
}
