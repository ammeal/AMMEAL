package com.ammeal.widget.ui.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.ammeal.widget.AmmealApplication
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

open class AmmealWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AmmealGlanceWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val app = context.applicationContext as AmmealApplication
        val manager = GlanceAppWidgetManager(context)
        MainScope().launch {
            for (appWidgetId in appWidgetIds) {
                runCatching {
                    val glanceId = manager.getGlanceIdBy(appWidgetId)
                    app.container.dataStore.removeWidgetConfig(glanceId.toString())
                }
            }
        }
    }
}

class AmmealWidget2x2Receiver : AmmealWidgetReceiver()
class AmmealWidget3x1Receiver : AmmealWidgetReceiver()
class AmmealWidget4x1Receiver : AmmealWidgetReceiver()
class AmmealWidget3x2Receiver : AmmealWidgetReceiver()
class AmmealWidget4x2Receiver : AmmealWidgetReceiver()
