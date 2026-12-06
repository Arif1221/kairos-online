package com.skarif.kairos.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context

/** Music Controls: the five transport buttons. Drawn and kept current by [KairosWidget.push]. */
class KairosControlsWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = KairosWidget.refresh(context)
}
