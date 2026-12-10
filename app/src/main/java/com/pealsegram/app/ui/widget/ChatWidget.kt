package com.pealsegram.app.ui.widget

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.pealsegram.app.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ChatWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = context.getSharedPreferences(WidgetPrefs.NAME, Context.MODE_PRIVATE)
        val title = prefs.getString(WidgetPrefs.TITLE, "PealseGram") ?: "PealseGram"
        val preview = prefs.getString(WidgetPrefs.PREVIEW, "Чаты под рукой") ?: "Чаты под рукой"

        provideContent {
            val background = ColorProvider(
                day = Color(0xFFF7FAF9),
                night = Color(0xFF101815)
            )
            val onBackground = ColorProvider(
                day = Color(0xFF0C1512),
                night = Color(0xFFECF3F0)
            )
            val secondary = ColorProvider(
                day = Color(0xFF4E5D58),
                night = Color(0xFFB9C5C1)
            )
            val accent = ColorProvider(
                day = Color(0xFF0B7A72),
                night = Color(0xFF12B8A6)
            )
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(background)
                    .padding(14.dp)
                    .clickable(
                        actionStartActivity(Intent(context, MainActivity::class.java))
                    )
            ) {
                Text(
                    text = "PealseGram",
                    style = TextStyle(
                        color = accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                Text(
                    text = title,
                    maxLines = 1,
                    style = TextStyle(
                        color = onBackground,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = preview,
                    maxLines = 2,
                    style = TextStyle(
                        color = secondary,
                        fontSize = 13.sp
                    )
                )
            }
        }
    }
}

class ChatWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ChatWidget()
}

object WidgetPrefs {
    const val NAME = "pealsegram_widget"
    const val TITLE = "last_title"
    const val PREVIEW = "last_preview"
}

object WidgetUpdater {
    fun saveAndRefresh(context: Context, title: String, preview: String) {
        context.getSharedPreferences(WidgetPrefs.NAME, Context.MODE_PRIVATE).edit()
            .putString(WidgetPrefs.TITLE, title)
            .putString(WidgetPrefs.PREVIEW, preview)
            .apply()
        CoroutineScope(Dispatchers.Default).launch {
            runCatching { ChatWidget().updateAll(context.applicationContext) }
        }
    }
}
