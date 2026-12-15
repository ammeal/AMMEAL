package com.ammeal.widget.ui.config

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.lifecycleScope
import com.ammeal.widget.AmmealApplication
import com.ammeal.widget.R
import com.ammeal.widget.data.local.WidgetConfig
import com.ammeal.widget.data.local.WidgetDisplayMode
import com.ammeal.widget.data.model.AppSettings
import com.ammeal.widget.ui.theme.AmmealColors
import com.ammeal.widget.ui.theme.AmmealPalette
import com.ammeal.widget.ui.widget.AmmealGlanceWidget
import kotlinx.coroutines.launch
import java.time.LocalDate

class WidgetConfigActivity : ComponentActivity() {

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val app = applicationContext as AmmealApplication
        val manager = GlanceAppWidgetManager(this)

        lifecycleScope.launch {
            val glanceId = manager.getGlanceIdBy(appWidgetId)
            val existing = app.container.dataStore.getWidgetConfig(glanceId.toString())

            setContent {
                val settings by app.container.dataStore.appSettingsFlow.collectAsState(
                    initial = AppSettings()
                )
                val palette = AmmealColors.paletteFor(settings.themeMode)

                WidgetConfigScreen(
                    initialMode = existing.mode,
                    palette = palette,
                    onConfirm = { selectedMode ->
                        lifecycleScope.launch {
                            val todayStr = LocalDate.now().toString()
                            app.container.dataStore.saveWidgetConfig(
                                glanceId.toString(),
                                WidgetConfig(
                                    mode = selectedMode,
                                    selectedDate = if (selectedMode == WidgetDisplayMode.WEEKLY) todayStr else null,
                                    selectedDateSetOn = if (selectedMode == WidgetDisplayMode.WEEKLY) todayStr else null
                                )
                            )
                            app.container.mealRepository.refreshCurrentWeek()
                            AmmealGlanceWidget().update(this@WidgetConfigActivity, glanceId)

                            val resultIntent = Intent().apply {
                                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                            }
                            setResult(Activity.RESULT_OK, resultIntent)
                            finish()
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun WidgetConfigScreen(
    initialMode: WidgetDisplayMode,
    palette: AmmealPalette,
    onConfirm: (WidgetDisplayMode) -> Unit
) {
    var selectedMode by remember { mutableStateOf(initialMode) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(id = R.drawable.ic_ammeal_logo),
                contentDescription = "암밀 로고",
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "암밀 (AMMEAL)",
                    color = palette.primaryText,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "당신의 아침, 점심, 저녁",
                    color = palette.mutedText,
                    fontSize = 13.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = "위젯 표시 방식을 선택하세요",
            color = palette.primaryText,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(12.dp))

        ModeOptionCard(
            title = "오늘의 식단",
            description = "홈 화면에서 오늘의 아침·점심·저녁을 바로 확인합니다.",
            selected = selectedMode == WidgetDisplayMode.TODAY,
            palette = palette,
            onClick = { selectedMode = WidgetDisplayMode.TODAY }
        )

        Spacer(modifier = Modifier.height(10.dp))

        ModeOptionCard(
            title = "주간 식단",
            description = "이전/다음 날짜를 넘겨가며 주간 식단을 조회할 수 있습니다.",
            selected = selectedMode == WidgetDisplayMode.WEEKLY,
            palette = palette,
            onClick = { selectedMode = WidgetDisplayMode.WEEKLY }
        )

        Spacer(modifier = Modifier.height(28.dp))

        Button(
            onClick = { onConfirm(selectedMode) },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AmmealColors.Green,
                contentColor = AmmealColors.Ivory
            )
        ) {
            Text(
                text = "위젯 적용하기",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ModeOptionCard(
    title: String,
    description: String,
    selected: Boolean,
    palette: AmmealPalette,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) palette.softGreenBg else palette.cardSurface,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) AmmealColors.Green else palette.divider
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                color = palette.primaryText,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                color = palette.mutedText,
                fontSize = 13.sp
            )
        }
    }
}
