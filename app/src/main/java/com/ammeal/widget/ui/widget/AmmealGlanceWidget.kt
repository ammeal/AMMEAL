package com.ammeal.widget.ui.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.ammeal.widget.AmmealApplication
import com.ammeal.widget.R
import com.ammeal.widget.data.local.WidgetConfig
import com.ammeal.widget.data.local.WidgetDisplayMode
import com.ammeal.widget.data.model.AppSettings
import com.ammeal.widget.data.model.DailyMenu
import com.ammeal.widget.data.model.MealCache
import com.ammeal.widget.data.model.MealCourse
import com.ammeal.widget.data.model.MealType
import com.ammeal.widget.data.model.ThemeMode
import com.ammeal.widget.ui.main.MainActivity
import com.ammeal.widget.ui.theme.AmmealColors
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class AmmealGlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as AmmealApplication
        val dataStore = app.container.dataStore
        val repo = app.container.mealRepository

        val initialCache = repo.getCached()
        val initialConfig = dataStore.getWidgetConfig(id.toString())
        val initialSettings = dataStore.getAppSettings()

        val initialTarget = resolveTargetDate(initialConfig)
        if (!initialCache.menusByDate.containsKey(initialTarget.toString()) && initialCache.lastAttemptEpochMillis == null) {
            repo.refreshWeekForDate(initialTarget)
        }

        provideContent {
            val size = LocalSize.current
            val cache by dataStore.mealCacheFlow.collectAsState(initial = initialCache)
            val config by dataStore.widgetConfigFlow(id.toString()).collectAsState(initial = initialConfig)
            val settings by dataStore.appSettingsFlow.collectAsState(initial = initialSettings)
            val targetDate = resolveTargetDate(config)

            AmmealWidgetContent(
                size = size,
                cache = cache,
                config = config,
                settings = settings,
                targetDate = targetDate
            )
        }
    }

    private fun resolveTargetDate(config: WidgetConfig): LocalDate {
        val today = LocalDate.now()
        if (config.mode == WidgetDisplayMode.WEEKLY &&
            config.selectedDateSetOn == today.toString() &&
            !config.selectedDate.isNullOrBlank()
        ) {
            return runCatching { LocalDate.parse(config.selectedDate) }.getOrDefault(today)
        }
        return today
    }
}

@Composable
private fun AmmealWidgetContent(
    size: DpSize,
    cache: MealCache,
    config: WidgetConfig,
    settings: AppSettings,
    targetDate: LocalDate
) {
    val isSlimBar = size.height < 95.dp
    val isCompact = size.width < 245.dp
    val isTall = size.height >= 200.dp

    val todayStr = LocalDate.now().toString()
    val hasManualTab = config.selectedMealTab != null && config.selectedMealTabDate == todayStr
    val activeMeal = if (hasManualTab) {
        config.selectedMealTab!!
    } else {
        defaultMealForCurrentTime(settings = settings)
    }

    val dailyMenu = cache.menusByDate[targetDate.toString()]
    val themeMode = settings.themeMode
    val bgAlpha = settings.backgroundAlpha.alpha
    val bgProvider = AmmealColors.glanceProvider(
        mode = themeMode,
        light = AmmealColors.Light.background.copy(alpha = bgAlpha),
        dark = AmmealColors.Dark.background.copy(alpha = bgAlpha)
    )

    if (isSlimBar) {
        SlimBarWidgetView(
            dailyMenu = dailyMenu,
            targetDate = targetDate,
            activeMeal = activeMeal,
            hasError = !cache.lastError.isNullOrBlank(),
            settings = settings,
            bgProvider = bgProvider
        )
        return
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(bgProvider)
            .cornerRadius(16.dp)
            .padding(
                horizontal = if (isCompact) 8.dp else 12.dp,
                vertical = if (isCompact) 8.dp else 10.dp
            )
    ) {
        WidgetHeader(
            isCompact = isCompact,
            isWeeklyMode = config.mode == WidgetDisplayMode.WEEKLY,
            targetDate = targetDate,
            cache = cache,
            themeMode = themeMode
        )

        if (config.mode == WidgetDisplayMode.WEEKLY) {
            Spacer(modifier = GlanceModifier.height(5.dp))
            WeeklyNavBar(isCompact = isCompact, targetDate = targetDate, themeMode = themeMode)
        }

        if (!cache.lastError.isNullOrBlank()) {
            Spacer(modifier = GlanceModifier.height(5.dp))
            StatusBanner(
                hasCachedData = dailyMenu != null && dailyMenu.hasAnyMeal(),
                lastSuccessMillis = cache.lastSuccessEpochMillis,
                themeMode = themeMode
            )
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        when {
            dailyMenu == null -> {
                EmptyStateBox(
                    message = if (cache.lastError != null) {
                        "네트워크 연결을 확인한 뒤\n새로고침을 눌러 주세요."
                    } else {
                        "등록된 식단 정보가 없습니다."
                    },
                    themeMode = themeMode
                )
            }
            !dailyMenu.hasAnyMeal() -> {
                EmptyStateBox(message = "등록된 식단이 없습니다.", themeMode = themeMode)
            }
            isCompact -> {
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    Box(modifier = GlanceModifier.defaultWeight().fillMaxWidth()) {
                        CompactMealView(
                            dailyMenu = dailyMenu,
                            activeMeal = activeMeal,
                            settings = settings
                        )
                    }
                    if (!dailyMenu.notice.isNullOrBlank()) {
                        Spacer(modifier = GlanceModifier.height(4.dp))
                        NoticeBanner(notice = dailyMenu.notice, themeMode = themeMode)
                    }
                }
            }
            isTall -> {
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    Box(modifier = GlanceModifier.defaultWeight().fillMaxWidth()) {
                        LargeMealListView(
                            dailyMenu = dailyMenu,
                            activeMeal = activeMeal,
                            settings = settings
                        )
                    }
                    if (!dailyMenu.notice.isNullOrBlank()) {
                        Spacer(modifier = GlanceModifier.height(5.dp))
                        NoticeBanner(notice = dailyMenu.notice, themeMode = themeMode)
                    }
                }
            }
            else -> {
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    Box(modifier = GlanceModifier.defaultWeight().fillMaxWidth()) {
                        MediumMealGridView(
                            dailyMenu = dailyMenu,
                            activeMeal = activeMeal,
                            settings = settings
                        )
                    }
                    if (!dailyMenu.notice.isNullOrBlank()) {
                        Spacer(modifier = GlanceModifier.height(4.dp))
                        NoticeBanner(notice = dailyMenu.notice, themeMode = themeMode)
                    }
                }
            }
        }
    }
}

@Composable
private fun SlimBarWidgetView(
    dailyMenu: DailyMenu?,
    targetDate: LocalDate,
    activeMeal: MealType,
    hasError: Boolean,
    settings: AppSettings,
    bgProvider: ColorProvider
) {
    val themeMode = settings.themeMode
    val textDelta = settings.textScale.deltaSp
    val primaryText = AmmealColors.glanceProvider(themeMode, AmmealColors.Light.primaryText, AmmealColors.Dark.primaryText)
    val mutedText = AmmealColors.glanceProvider(themeMode, AmmealColors.Light.mutedText, AmmealColors.Dark.mutedText)
    val cardBg = AmmealColors.glanceProvider(themeMode, AmmealColors.Light.cardSurface, AmmealColors.Dark.cardSurface)

    val courses = dailyMenu?.coursesFor(activeMeal).orEmpty()
    val menuText = when {
        dailyMenu == null -> if (hasError) "네트워크 오류 · 새로고침 필요" else "등록된 식단 없음"
        courses.isEmpty() -> "등록된 ${activeMeal.label} 메뉴가 없습니다"
        else -> courses.joinToString("  /  ") { it.cleanedItems().joinToString(" · ") }
    }

    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(bgProvider)
            .cornerRadius(14.dp)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = GlanceModifier.clickable(actionRunCallback<CycleMealTabAction>())
        ) {
            Box(
                modifier = GlanceModifier
                    .background(ColorProvider(mealAccentColor(activeMeal)))
                    .cornerRadius(8.dp)
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "${activeMeal.label} ▾",
                    style = TextStyle(
                        color = ColorProvider(
                            if (activeMeal == MealType.LUNCH) AmmealColors.Black else AmmealColors.Ivory
                        ),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            Spacer(modifier = GlanceModifier.height(2.dp))
            Text(
                text = "${targetDate.monthValue}/${targetDate.dayOfMonth}",
                style = TextStyle(
                    color = mutedText,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }

        Spacer(modifier = GlanceModifier.width(8.dp))

        Box(
            modifier = GlanceModifier
                .defaultWeight()
                .clickable(actionStartActivity<MainActivity>()),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = menuText,
                style = TextStyle(
                    color = primaryText,
                    fontSize = (11.5f + textDelta).sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 3
            )
        }

        Spacer(modifier = GlanceModifier.width(6.dp))

        Box(
            modifier = GlanceModifier
                .background(cardBg)
                .cornerRadius(8.dp)
                .clickable(actionRunCallback<RefreshAction>())
                .padding(5.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_refresh),
                contentDescription = "새로고침",
                modifier = GlanceModifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun WidgetHeader(
    isCompact: Boolean,
    isWeeklyMode: Boolean,
    targetDate: LocalDate,
    cache: MealCache,
    themeMode: ThemeMode
) {
    val primaryText = AmmealColors.glanceProvider(themeMode, AmmealColors.Light.primaryText, AmmealColors.Dark.primaryText)
    val mutedText = AmmealColors.glanceProvider(themeMode, AmmealColors.Light.mutedText, AmmealColors.Dark.mutedText)
    val cardBg = AmmealColors.glanceProvider(themeMode, AmmealColors.Light.cardSurface, AmmealColors.Dark.cardSurface)

    val dateText = formatKoreanDate(targetDate)
    val updatedText = formatUpdatedTime(cache.lastSuccessEpochMillis)

    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_ammeal_logo),
            contentDescription = "암밀 설정 열기",
            modifier = GlanceModifier
                .size(if (isCompact) 20.dp else 26.dp)
                .clickable(actionStartActivity<MainActivity>())
        )
        Spacer(modifier = GlanceModifier.width(6.dp))

        Column(
            modifier = GlanceModifier
                .defaultWeight()
                .clickable(actionStartActivity<MainActivity>())
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (isCompact) dateText else "암밀 · $dateText",
                    style = TextStyle(
                        color = primaryText,
                        fontSize = if (isCompact) 13.sp else 14.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                if (!isWeeklyMode && targetDate == LocalDate.now()) {
                    Spacer(modifier = GlanceModifier.width(5.dp))
                    Box(
                        modifier = GlanceModifier
                            .background(ColorProvider(AmmealColors.Lime))
                            .cornerRadius(6.dp)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "오늘",
                            style = TextStyle(
                                color = ColorProvider(AmmealColors.Black),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
            if (!isCompact) {
                Text(
                    text = updatedText,
                    style = TextStyle(
                        color = mutedText,
                        fontSize = 10.sp
                    ),
                    maxLines = 1
                )
            }
        }

        Box(
            modifier = GlanceModifier
                .background(cardBg)
                .cornerRadius(8.dp)
                .clickable(actionRunCallback<RefreshAction>())
                .padding(if (isCompact) 5.dp else 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_refresh),
                contentDescription = "새로고침",
                modifier = GlanceModifier.size(if (isCompact) 14.dp else 16.dp)
            )
        }
    }
}

@Composable
private fun WeeklyNavBar(
    isCompact: Boolean,
    targetDate: LocalDate,
    themeMode: ThemeMode
) {
    val primaryText = AmmealColors.glanceProvider(themeMode, AmmealColors.Light.primaryText, AmmealColors.Dark.primaryText)
    val cardBg = AmmealColors.glanceProvider(themeMode, AmmealColors.Light.cardSurface, AmmealColors.Dark.cardSurface)

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(cardBg)
            .cornerRadius(10.dp)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavChip(
            label = "◀ 이전",
            textColor = primaryText,
            onClick = actionRunCallback<PrevDayAction>()
        )
        Spacer(modifier = GlanceModifier.defaultWeight())
        if (targetDate == LocalDate.now()) {
            Box(
                modifier = GlanceModifier
                    .background(ColorProvider(AmmealColors.Yellow))
                    .cornerRadius(6.dp)
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "오늘",
                    style = TextStyle(
                        color = ColorProvider(AmmealColors.Black),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
        Spacer(modifier = GlanceModifier.defaultWeight())
        NavChip(
            label = "다음 ▶",
            textColor = primaryText,
            onClick = actionRunCallback<NextDayAction>()
        )
    }
}

@Composable
private fun NavChip(
    label: String,
    textColor: ColorProvider,
    onClick: androidx.glance.action.Action
) {
    Box(
        modifier = GlanceModifier
            .clickable(onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = textColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        )
    }
}

@Composable
private fun StatusBanner(
    hasCachedData: Boolean,
    lastSuccessMillis: Long?,
    themeMode: ThemeMode
) {
    val bg = if (hasCachedData) {
        AmmealColors.glanceProvider(themeMode, AmmealColors.Light.softYellowBg, AmmealColors.Dark.softYellowBg)
    } else {
        AmmealColors.glanceProvider(themeMode, AmmealColors.Light.softRedBg, AmmealColors.Dark.softRedBg)
    }
    val primaryText = AmmealColors.glanceProvider(themeMode, AmmealColors.Light.primaryText, AmmealColors.Dark.primaryText)
    val accent = if (hasCachedData) AmmealColors.Orange else AmmealColors.Red
    val text = if (hasCachedData) {
        "오프라인 · 저장된 식단 (${formatUpdatedTime(lastSuccessMillis)})"
    } else {
        "식단 불러오기 실패 · 네트워크 확인 필요"
    }

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(bg)
            .cornerRadius(8.dp)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = GlanceModifier
                .size(6.dp)
                .background(ColorProvider(accent))
                .cornerRadius(3.dp)
        ) {}
        Spacer(modifier = GlanceModifier.width(6.dp))
        Text(
            text = text,
            style = TextStyle(
                color = primaryText,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun CompactMealView(
    dailyMenu: DailyMenu,
    activeMeal: MealType,
    settings: AppSettings
) {
    val themeMode = settings.themeMode
    val textDelta = settings.textScale.deltaSp
    val cardBg = AmmealColors.glanceProvider(themeMode, AmmealColors.Light.cardSurface, AmmealColors.Dark.cardSurface)
    val tabDefaultText = AmmealColors.glanceProvider(themeMode, AmmealColors.Light.primaryText, AmmealColors.Dark.primaryText)
    val mutedText = AmmealColors.glanceProvider(themeMode, AmmealColors.Light.mutedText, AmmealColors.Dark.mutedText)

    Column(modifier = GlanceModifier.fillMaxSize()) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MealType.entries.forEachIndexed { index, type ->
                val selected = type == activeMeal
                val bg = if (selected) ColorProvider(mealAccentColor(type)) else cardBg
                val fg = if (selected) {
                    ColorProvider(if (type == MealType.LUNCH) AmmealColors.Black else AmmealColors.Ivory)
                } else {
                    tabDefaultText
                }
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .background(bg)
                        .cornerRadius(8.dp)
                        .clickable(
                            actionRunCallback<SelectMealTabAction>(
                                actionParametersOf(PARAM_MEAL_TYPE to type.name)
                            )
                        )
                        .padding(vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = type.label,
                        style = TextStyle(
                            color = fg,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                if (index < MealType.entries.lastIndex) {
                    Spacer(modifier = GlanceModifier.width(4.dp))
                }
            }
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        val courses = dailyMenu.coursesFor(activeMeal)
        LazyColumn(modifier = GlanceModifier.defaultWeight().fillMaxWidth()) {
            if (courses.isEmpty()) {
                item {
                    Box(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .background(cardBg)
                            .cornerRadius(10.dp)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "등록된 메뉴가 없습니다.",
                            style = TextStyle(
                                color = mutedText,
                                fontSize = (12.5f + textDelta).sp
                            )
                        )
                    }
                }
            } else {
                courses.forEachIndexed { idx, course ->
                    item {
                        Column(modifier = GlanceModifier.fillMaxWidth()) {
                            Box(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .background(cardBg)
                                    .cornerRadius(10.dp)
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                ReadableCourseBlock(
                                    course = course,
                                    mainFontSp = 13.5f + textDelta,
                                    subFontSp = 12f + textDelta,
                                    themeMode = themeMode,
                                    highlightKeywords = settings.highlightKeywords
                                )
                            }
                            if (idx < courses.lastIndex) {
                                Spacer(modifier = GlanceModifier.height(5.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediumMealGridView(
    dailyMenu: DailyMenu,
    activeMeal: MealType,
    settings: AppSettings
) {
    Row(modifier = GlanceModifier.fillMaxSize()) {
        MealColumnCard(
            type = MealType.BREAKFAST,
            courses = dailyMenu.breakfast,
            isActive = activeMeal == MealType.BREAKFAST,
            settings = settings,
            modifier = GlanceModifier.defaultWeight().fillMaxSize()
        )
        Spacer(modifier = GlanceModifier.width(6.dp))
        MealColumnCard(
            type = MealType.LUNCH,
            courses = dailyMenu.lunch,
            isActive = activeMeal == MealType.LUNCH,
            settings = settings,
            modifier = GlanceModifier.defaultWeight().fillMaxSize()
        )
        Spacer(modifier = GlanceModifier.width(6.dp))
        MealColumnCard(
            type = MealType.DINNER,
            courses = dailyMenu.dinner,
            isActive = activeMeal == MealType.DINNER,
            settings = settings,
            modifier = GlanceModifier.defaultWeight().fillMaxSize()
        )
    }
}

@Composable
private fun LargeMealListView(
    dailyMenu: DailyMenu,
    activeMeal: MealType,
    settings: AppSettings
) {
    LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
        item {
            Column(modifier = GlanceModifier.fillMaxWidth()) {
                MealRowCard(
                    type = MealType.BREAKFAST,
                    courses = dailyMenu.breakfast,
                    isActive = activeMeal == MealType.BREAKFAST,
                    settings = settings
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
            }
        }
        item {
            Column(modifier = GlanceModifier.fillMaxWidth()) {
                MealRowCard(
                    type = MealType.LUNCH,
                    courses = dailyMenu.lunch,
                    isActive = activeMeal == MealType.LUNCH,
                    settings = settings
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
            }
        }
        item {
            MealRowCard(
                type = MealType.DINNER,
                courses = dailyMenu.dinner,
                isActive = activeMeal == MealType.DINNER,
                settings = settings
            )
        }
    }
}

@Composable
private fun MealColumnCard(
    type: MealType,
    courses: List<MealCourse>,
    isActive: Boolean,
    settings: AppSettings,
    modifier: GlanceModifier = GlanceModifier
) {
    val themeMode = settings.themeMode
    val textDelta = settings.textScale.deltaSp
    val cardBg = if (isActive) {
        AmmealColors.glanceProvider(themeMode, AmmealColors.Light.activeHighlightBg, AmmealColors.Dark.activeHighlightBg)
    } else {
        AmmealColors.glanceProvider(themeMode, AmmealColors.Light.cardSurface, AmmealColors.Dark.cardSurface)
    }
    val mutedText = AmmealColors.glanceProvider(themeMode, AmmealColors.Light.mutedText, AmmealColors.Dark.mutedText)
    val dividerColor = AmmealColors.glanceProvider(themeMode, AmmealColors.Light.divider, AmmealColors.Dark.divider)

    Column(
        modifier = modifier
            .background(cardBg)
            .cornerRadius(10.dp)
            .padding(8.dp)
    ) {
        MealBadge(type = type, isActive = isActive)
        Spacer(modifier = GlanceModifier.height(6.dp))
        LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
            if (courses.isEmpty()) {
                item {
                    Text(
                        text = "메뉴 없음",
                        style = TextStyle(
                            color = mutedText,
                            fontSize = (12f + textDelta).sp
                        )
                    )
                }
            } else {
                courses.forEachIndexed { idx, course ->
                    item {
                        Column(modifier = GlanceModifier.fillMaxWidth()) {
                            ReadableCourseBlock(
                                course = course,
                                mainFontSp = 13f + textDelta,
                                subFontSp = 11.5f + textDelta,
                                themeMode = themeMode,
                                highlightKeywords = settings.highlightKeywords
                            )
                            if (idx < courses.lastIndex) {
                                Spacer(modifier = GlanceModifier.height(5.dp))
                                Box(
                                    modifier = GlanceModifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(dividerColor)
                                ) {}
                                Spacer(modifier = GlanceModifier.height(5.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MealRowCard(
    type: MealType,
    courses: List<MealCourse>,
    isActive: Boolean,
    settings: AppSettings
) {
    val themeMode = settings.themeMode
    val textDelta = settings.textScale.deltaSp
    val cardBg = if (isActive) {
        AmmealColors.glanceProvider(themeMode, AmmealColors.Light.activeHighlightBg, AmmealColors.Dark.activeHighlightBg)
    } else {
        AmmealColors.glanceProvider(themeMode, AmmealColors.Light.cardSurface, AmmealColors.Dark.cardSurface)
    }
    val mutedText = AmmealColors.glanceProvider(themeMode, AmmealColors.Light.mutedText, AmmealColors.Dark.mutedText)
    val dividerColor = AmmealColors.glanceProvider(themeMode, AmmealColors.Light.divider, AmmealColors.Dark.divider)

    Column(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(cardBg)
            .cornerRadius(10.dp)
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        MealBadge(type = type, isActive = isActive)
        Spacer(modifier = GlanceModifier.height(6.dp))
        if (courses.isEmpty()) {
            Text(
                text = "등록된 메뉴가 없습니다.",
                style = TextStyle(
                    color = mutedText,
                    fontSize = (13f + textDelta).sp
                )
            )
        } else {
            courses.forEachIndexed { idx, course ->
                ReadableCourseBlock(
                    course = course,
                    mainFontSp = 14f + textDelta,
                    subFontSp = 12.5f + textDelta,
                    themeMode = themeMode,
                    highlightKeywords = settings.highlightKeywords
                )
                if (idx < courses.lastIndex) {
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    Box(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(dividerColor)
                    ) {}
                    Spacer(modifier = GlanceModifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun MealBadge(
    type: MealType,
    isActive: Boolean
) {
    val bg = mealAccentColor(type)
    val fg = if (type == MealType.LUNCH) AmmealColors.Black else AmmealColors.Ivory
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = GlanceModifier
                .background(ColorProvider(bg))
                .cornerRadius(6.dp)
                .clickable(
                    actionRunCallback<SelectMealTabAction>(
                        actionParametersOf(PARAM_MEAL_TYPE to type.name)
                    )
                )
                .padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
            Text(
                text = type.label,
                style = TextStyle(
                    color = ColorProvider(fg),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }
        if (isActive) {
            Spacer(modifier = GlanceModifier.width(5.dp))
            Text(
                text = "지금",
                style = TextStyle(
                    color = ColorProvider(AmmealColors.Green),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}

@Composable
private fun NoticeBanner(
    notice: String,
    themeMode: ThemeMode
) {
    val bg = AmmealColors.glanceProvider(themeMode, AmmealColors.Light.softGreenBg, AmmealColors.Dark.softGreenBg)
    val textColor = AmmealColors.glanceProvider(themeMode, AmmealColors.Light.primaryText, AmmealColors.Dark.primaryText)
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(bg)
            .cornerRadius(8.dp)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "안내 · $notice",
            style = TextStyle(
                color = textColor,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun ReadableCourseBlock(
    course: MealCourse,
    mainFontSp: Float,
    subFontSp: Float,
    themeMode: ThemeMode,
    highlightKeywords: String = ""
) {
    val items = course.cleanedItems()
    if (items.isEmpty()) return

    val keywords = highlightKeywords.split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    val matched = keywords.isNotEmpty() && items.any { item ->
        keywords.any { kw -> item.contains(kw, ignoreCase = true) }
    }

    val primaryText = if (matched) {
        ColorProvider(AmmealColors.Green)
    } else {
        AmmealColors.glanceProvider(themeMode, AmmealColors.Light.primaryText, AmmealColors.Dark.primaryText)
    }
    val mutedText = AmmealColors.glanceProvider(themeMode, AmmealColors.Light.mutedText, AmmealColors.Dark.mutedText)

    val mainDish = items.first()
    val sideDishes = items.drop(1)

    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Text(
            text = if (matched) "★ $mainDish" else mainDish,
            style = TextStyle(
                color = primaryText,
                fontSize = mainFontSp.sp,
                fontWeight = FontWeight.Bold
            )
        )
        if (sideDishes.isNotEmpty()) {
            Spacer(modifier = GlanceModifier.height(2.dp))
            Text(
                text = sideDishes.joinToString(" · "),
                style = TextStyle(
                    color = mutedText,
                    fontSize = subFontSp.sp,
                    fontWeight = FontWeight.Medium
                )
            )
        }
    }
}

@Composable
private fun EmptyStateBox(
    message: String,
    themeMode: ThemeMode
) {
    val cardBg = AmmealColors.glanceProvider(themeMode, AmmealColors.Light.cardSurface, AmmealColors.Dark.cardSurface)
    val mutedText = AmmealColors.glanceProvider(themeMode, AmmealColors.Light.mutedText, AmmealColors.Dark.mutedText)

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(cardBg)
            .cornerRadius(12.dp)
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = TextStyle(
                color = mutedText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        )
    }
}

private fun mealAccentColor(type: MealType): Color = when (type) {
    MealType.BREAKFAST -> AmmealColors.Green
    MealType.LUNCH -> AmmealColors.Yellow
    MealType.DINNER -> AmmealColors.Red
}

fun defaultMealForCurrentTime(
    now: LocalTime = LocalTime.now(),
    settings: AppSettings = AppSettings()
): MealType {
    val minutes = now.hour * 60 + now.minute
    return when {
        minutes <= settings.breakfastEndMinutes -> MealType.BREAKFAST
        minutes <= settings.lunchEndMinutes -> MealType.LUNCH
        else -> MealType.DINNER
    }
}

private fun formatKoreanDate(date: LocalDate): String {
    val day = when (date.dayOfWeek) {
        DayOfWeek.MONDAY -> "월"
        DayOfWeek.TUESDAY -> "화"
        DayOfWeek.WEDNESDAY -> "수"
        DayOfWeek.THURSDAY -> "목"
        DayOfWeek.FRIDAY -> "금"
        DayOfWeek.SATURDAY -> "토"
        DayOfWeek.SUNDAY -> "일"
    }
    return "${date.monthValue}/${date.dayOfMonth} ($day)"
}

private fun formatUpdatedTime(epochMillis: Long?): String {
    if (epochMillis == null) return "갱신 대기 중"
    val formatter = DateTimeFormatter.ofPattern("MM/dd HH:mm")
    val zdt = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
    return "${zdt.format(formatter)} 갱신"
}
