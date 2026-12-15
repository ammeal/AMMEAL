package com.ammeal.widget.ui.main

import android.app.TimePickerDialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import com.ammeal.widget.AmmealApplication
import com.ammeal.widget.R
import com.ammeal.widget.data.model.AppSettings
import com.ammeal.widget.data.model.MealCache
import com.ammeal.widget.data.model.ThemeMode
import com.ammeal.widget.data.model.WidgetBackgroundAlpha
import com.ammeal.widget.data.model.WidgetTextScale
import com.ammeal.widget.ui.theme.AmmealColors
import com.ammeal.widget.ui.theme.AmmealPalette
import com.ammeal.widget.ui.widget.AmmealGlanceWidget
import com.ammeal.widget.ui.widget.AmmealWidget2x2Receiver
import com.ammeal.widget.ui.widget.AmmealWidget3x2Receiver
import com.ammeal.widget.ui.widget.AmmealWidget4x1Receiver
import com.ammeal.widget.ui.widget.AmmealWidget4x2Receiver
import com.ammeal.widget.ui.widget.AmmealWidgetReceiver
import com.ammeal.widget.worker.MealSyncWorker
import com.ammeal.widget.worker.WidgetScheduleReceiver
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = applicationContext as AmmealApplication

        setContent {
            val settings by app.container.dataStore.appSettingsFlow.collectAsState(
                initial = AppSettings()
            )
            val cache by app.container.dataStore.mealCacheFlow.collectAsState(
                initial = MealCache()
            )
            val scope = rememberCoroutineScope()
            var isSyncing by remember { mutableStateOf(false) }

            val updateSettings: (AppSettings) -> Unit = { next ->
                scope.launch {
                    app.container.dataStore.saveAppSettings(next)
                    if (next.syncIntervalHours != settings.syncIntervalHours) {
                        MealSyncWorker.schedulePeriodicSync(
                            this@MainActivity,
                            intervalHours = next.syncIntervalHours,
                            replaceExisting = true
                        )
                    }
                    if (next.breakfastEndMinutes != settings.breakfastEndMinutes ||
                        next.lunchEndMinutes != settings.lunchEndMinutes
                    ) {
                        val manager = GlanceAppWidgetManager(this@MainActivity)
                        for (id in manager.getGlanceIds(AmmealGlanceWidget::class.java)) {
                            val key = id.toString()
                            val cfg = app.container.dataStore.getWidgetConfig(key)
                            if (cfg.selectedMealTab != null) {
                                app.container.dataStore.saveWidgetConfig(
                                    key,
                                    cfg.copy(selectedMealTab = null, selectedMealTabDate = null)
                                )
                            }
                        }
                        WidgetScheduleReceiver.scheduleNextUpdate(this@MainActivity, next)
                    }
                    AmmealGlanceWidget().updateAll(this@MainActivity)
                }
            }

            SettingsScreen(
                settings = settings,
                cache = cache,
                isSyncing = isSyncing,
                onUpdateSettings = updateSettings,
                onSyncNow = {
                    scope.launch {
                        isSyncing = true
                        app.container.mealRepository.refreshCurrentWeek()
                        AmmealGlanceWidget().updateAll(this@MainActivity)
                        isSyncing = false
                    }
                }
            )
        }
    }
}

@Composable
private fun SettingsScreen(
    settings: AppSettings,
    cache: MealCache,
    isSyncing: Boolean,
    onUpdateSettings: (AppSettings) -> Unit,
    onSyncNow: () -> Unit
) {
    val palette = AmmealColors.paletteFor(settings.themeMode)
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_ammeal_logo),
                contentDescription = "암밀 로고",
                modifier = Modifier.size(42.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "암밀 설정",
                    color = palette.primaryText,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "당신의 아침, 점심, 저녁 · 연암대 식단 위젯",
                    color = palette.mutedText,
                    fontSize = 13.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // 1. 테마 설정 (다크 모드)
        SectionTitle("테마 설정", palette)
        SettingsCard(palette) {
            Text(
                text = "화면 및 위젯 테마",
                color = palette.primaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))
            SegmentedOptionRow(
                options = ThemeMode.entries,
                selected = settings.themeMode,
                labelOf = { it.label },
                palette = palette,
                onSelect = { onUpdateSettings(settings.copy(themeMode = it)) }
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // 2. 식사 자동 전환 시간대
        SectionTitle("식사 자동 전환 시간대", palette)
        SettingsCard(palette) {
            TimeSettingRow(
                title = "아침 → 점심 전환 시각",
                subtitle = "이 시각까지 아침 식단을 우선 표시합니다",
                minutesOfDay = settings.breakfastEndMinutes,
                palette = palette,
                onClick = {
                    val h = settings.breakfastEndMinutes / 60
                    val m = settings.breakfastEndMinutes % 60
                    TimePickerDialog(context, { _, hour, minute ->
                        val next = (hour * 60 + minute).coerceAtMost(settings.lunchEndMinutes - 10)
                        onUpdateSettings(settings.copy(breakfastEndMinutes = next))
                    }, h, m, true).show()
                }
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                color = palette.divider
            )

            TimeSettingRow(
                title = "점심 → 저녁 전환 시각",
                subtitle = "이 시각까지 점심, 이후에는 저녁을 표시합니다",
                minutesOfDay = settings.lunchEndMinutes,
                palette = palette,
                onClick = {
                    val h = settings.lunchEndMinutes / 60
                    val m = settings.lunchEndMinutes % 60
                    TimePickerDialog(context, { _, hour, minute ->
                        val next = (hour * 60 + minute).coerceAtLeast(settings.breakfastEndMinutes + 10)
                        onUpdateSettings(settings.copy(lunchEndMinutes = next))
                    }, h, m, true).show()
                }
            )

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.background, RoundedCornerShape(10.dp))
                    .clickable {
                        onUpdateSettings(
                            settings.copy(
                                breakfastEndMinutes = 8 * 60 + 50,
                                lunchEndMinutes = 14 * 60
                            )
                        )
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "기본 시간대로 되돌리기 (08:50 / 14:00)",
                    color = palette.mutedText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // 3. 위젯 스타일 (글자 크기 & 배경 투명도)
        SectionTitle("위젯 표시 스타일", palette)
        SettingsCard(palette) {
            Text(
                text = "메뉴 글자 크기",
                color = palette.primaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))
            SegmentedOptionRow(
                options = WidgetTextScale.entries,
                selected = settings.textScale,
                labelOf = { it.label },
                palette = palette,
                onSelect = { onUpdateSettings(settings.copy(textScale = it)) }
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 14.dp),
                color = palette.divider
            )

            Text(
                text = "위젯 배경 투명도",
                color = palette.primaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))
            SegmentedOptionRow(
                options = WidgetBackgroundAlpha.entries,
                selected = settings.backgroundAlpha,
                labelOf = { it.label },
                palette = palette,
                onSelect = { onUpdateSettings(settings.copy(backgroundAlpha = it)) }
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // 3.5 관심 메뉴 키워드 강조
        var keywordDraft by remember { mutableStateOf(settings.highlightKeywords) }
        LaunchedEffect(settings.highlightKeywords) {
            keywordDraft = settings.highlightKeywords
        }
        SectionTitle("관심 메뉴 강조", palette)
        SettingsCard(palette) {
            Text(
                text = "좋아하는 메뉴 키워드 (쉼표로 구분)",
                color = palette.primaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "등록한 메뉴가 나오면 위젯에서 초록색 ★ 표시로 강조됩니다.",
                color = palette.mutedText,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = keywordDraft,
                    onValueChange = { keywordDraft = it },
                    placeholder = { Text("예: 돈까스, 제육, 치킨", fontSize = 13.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = palette.primaryText,
                        unfocusedTextColor = palette.primaryText,
                        focusedBorderColor = AmmealColors.Green,
                        unfocusedBorderColor = palette.divider
                    ),
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        onUpdateSettings(settings.copy(highlightKeywords = keywordDraft.trim()))
                        Toast.makeText(context, "강조 키워드를 저장했습니다.", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmmealColors.Green,
                        contentColor = AmmealColors.Ivory
                    )
                ) {
                    Text("저장", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // 3.8 홈 화면에 위젯 바로 추가
        SectionTitle("홈 화면에 위젯 바로 추가", palette)
        SettingsCard(palette) {
            Text(
                text = "원하는 크기를 누르면 홈 화면에 바로 위젯을 배치할 수 있습니다.",
                color = palette.mutedText,
                fontSize = 12.5.sp
            )
            Spacer(modifier = Modifier.height(10.dp))
            val presets = listOf(
                "2×2 미니" to AmmealWidget2x2Receiver::class.java,
                "3×2 콤팩트" to AmmealWidget3x2Receiver::class.java,
                "4×1 바" to AmmealWidget4x1Receiver::class.java,
                "4×2 가로" to AmmealWidget4x2Receiver::class.java,
                "자유 크기" to AmmealWidgetReceiver::class.java
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                presets.take(3).forEach { (label, receiverCls) ->
                    WidgetPinChip(label = label, palette = palette, modifier = Modifier.weight(1f)) {
                        requestPinWidget(context, receiverCls)
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                presets.drop(3).forEach { (label, receiverCls) ->
                    WidgetPinChip(label = label, palette = palette, modifier = Modifier.weight(1f)) {
                        requestPinWidget(context, receiverCls)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // 4. 데이터 동기화
        SectionTitle("데이터 동기화", palette)
        SettingsCard(palette) {
            Text(
                text = "자동 새로고침 주기",
                color = palette.primaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))
            SegmentedOptionRow(
                options = listOf(3, 6, 12),
                selected = settings.syncIntervalHours,
                labelOf = { "${it}시간마다" },
                palette = palette,
                onSelect = { onUpdateSettings(settings.copy(syncIntervalHours = it)) }
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 14.dp),
                color = palette.divider
            )

            Text(
                text = "마지막 정상 수집: ${formatTimestamp(cache.lastSuccessEpochMillis)}",
                color = palette.mutedText,
                fontSize = 13.sp
            )
            if (!cache.lastError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "최근 오류: ${cache.lastError}",
                    color = AmmealColors.Red,
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onSyncNow,
                enabled = !isSyncing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmmealColors.Green,
                    contentColor = AmmealColors.Ivory
                )
            ) {
                Text(
                    text = if (isSyncing) "식단 불러오는 중..." else "지금 바로 전체 위젯 새로고침",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun SectionTitle(title: String, palette: AmmealPalette) {
    Text(
        text = title,
        color = palette.primaryText,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun SettingsCard(
    palette: AmmealPalette,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = palette.cardSurface,
        border = BorderStroke(1.dp, palette.divider)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}

@Composable
private fun <T> SegmentedOptionRow(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    palette: AmmealPalette,
    onSelect: (T) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onSelect(option) },
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) AmmealColors.Green else palette.background,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isSelected) AmmealColors.Green else palette.divider
                )
            ) {
                Box(
                    modifier = Modifier.padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = labelOf(option),
                        color = if (isSelected) AmmealColors.Ivory else palette.primaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeSettingRow(
    title: String,
    subtitle: String,
    minutesOfDay: Int,
    palette: AmmealPalette,
    onClick: () -> Unit
) {
    val timeText = String.format("%02d:%02d", minutesOfDay / 60, minutesOfDay % 60)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.primaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                color = palette.mutedText,
                fontSize = 12.sp
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = palette.background,
            border = BorderStroke(1.dp, palette.primaryText)
        ) {
            Text(
                text = timeText,
                color = palette.primaryText,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

private fun formatTimestamp(epochMillis: Long?): String {
    if (epochMillis == null) return "아직 기록 없음"
    val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    return Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(formatter)
}

@Composable
private fun WidgetPinChip(
    label: String,
    palette: AmmealPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = palette.background,
        border = BorderStroke(1.dp, palette.divider)
    ) {
        Box(
            modifier = Modifier.padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "+ $label",
                color = palette.primaryText,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun requestPinWidget(context: android.content.Context, receiverClass: Class<*>) {
    val manager = AppWidgetManager.getInstance(context)
    if (manager.isRequestPinAppWidgetSupported) {
        val provider = ComponentName(context, receiverClass)
        manager.requestPinAppWidget(provider, null, null)
    } else {
        Toast.makeText(
            context,
            "현재 런처에서는 직접 홈 화면 길게 누르기로 위젯을 추가해 주세요.",
            Toast.LENGTH_SHORT
        ).show()
    }
}
