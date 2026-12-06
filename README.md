# 암밀 (AMMEAL) — 연암대학교 학생식당 Android 홈 화면 위젯

> **"당신의 아침, 점심, 저녁"**  
> 연암대학교 학생과 교직원이 별도 앱 실행이나 웹페이지 이동 없이 스마트폰 홈 화면에서 바로 학생식당 식단을 확인할 수 있도록 제작한 Android 네이티브 위젯 애플리케이션입니다.

- **현재 버전**: `v1.0.0-alpha` (`Alpha 1.0`, `versionCode = 1`)
- **개발 환경**: Kotlin, Android SDK 35 (`minSdk 26` / `targetSdk 35`), Jetpack Glance
- **데이터 출처**: [연암대학교 공식 주간 식단 안내](https://www.yonam.ac.kr/user/restaurantMenList.do?handle=418593&siteId=kr&id=kr_050501000000)

---

## 1. 프로젝트 배경 및 목표

기존 스마트캠퍼스 앱에서 학생식당 식단을 확인하려면 **앱 실행 → 메뉴 선택 → 외부 웹페이지 이동**의 여러 단계를 거쳐야 합니다.  
**암밀(AMMEAL)** 은 이 과정을 생략하고 홈 화면 위젯에서 당일 **아침·점심·저녁** 식단과 주간 식단을 즉시 확인할 수 있도록 설계했습니다.

### 설계 원칙
- **공식 데이터 단일 출처**: 연암대학교 공식 식단 페이지의 실제 등록 데이터만 파싱해 표시하며, 미등록 메뉴는 임의로 생성하지 않습니다.
- **오프라인 폴백(Fallback)**: 네트워크 오류 발생 시 기존에 정상 수집한 로컬 캐시 데이터를 유지해 화면 공백을 방지하고, 마지막 정상 갱신 시각과 오류 상태를 함께 안내합니다.
- **무서버·무료 스택**: 별도 백엔드 서버나 유료 API 없이 클라이언트 단에서 직접 HTTPS 수집·파싱·캐싱을 수행합니다.

---

## 2. 주요 기능

### 위젯 기능
- **오늘의 식단 / 주간 식단 모드**:
  - 위젯 추가 시 설정 화면(`WidgetConfigActivity`)에서 `오늘의 식단` 또는 `주간 식단` 모드를 선택할 수 있습니다.
  - 주간 식단 모드에서는 위젯 내부에서 `◀ 이전` / `오늘` / `다음 ▶` 버튼으로 날짜를 이동할 수 있으며, 캐시에 없는 주간으로 이동 시 해당 주간 데이터를 자동으로 추가 수집합니다.
- **시간대 자동 전환 + 수동 전환**:
  - 설정된 시간표에 따라 현재 식사(`아침` / `점심` / `저녁`)가 자동으로 선택·강조됩니다.
  - 위젯 상단 탭/배지를 눌러 수동으로 다른 끼니를 즉시 전환해 확인할 수 있습니다.
- **6종 크기 프리셋 + 반응형 레이아웃 (`SizeMode.Exact`)**:
  - 홈 화면 위젯 목록에서 자주 쓰는 배열을 바로 선택할 수 있으며, 크기 조절 시 실제 위젯 픽셀 영역에 맞춰 레이아웃이 자동 전환됩니다.
  - `자유 크기 (4×3 기본)` / `2×2 미니` / `3×1 슬림 바` / `4×1 와이드 바` / `3×2 콤팩트` / `4×2 가로형`
- **수동·자동 새로고침 및 상태 표시**:
  - 우측 상단 새로고침 버튼(`↻`)으로 즉시 갱신할 수 있으며, `WorkManager`가 백그라운드에서 주기적으로 식단을 동기화합니다.
  - 마지막 정상 갱신 시각(`MM/dd HH:mm 갱신`) 및 오프라인 캐시 사용 배너를 표시합니다.

### 앱 설정 기능 (`MainActivity`)
앱 아이콘으로 실행하면 식단 미리보기 대신 **위젯 설정 화면**이 열리며, 변경 사항은 모든 활성 위젯에 즉시 반영됩니다.
- **테마 설정 (다크 모드)**: `시스템 설정`(기본) / `라이트` / `다크`
- **식사 자동 전환 시간대**: 아침→점심 전환 시각(기본 `08:50`), 점심→저녁 전환 시각(기본 `14:00`) 타임피커 설정 및 기본값 복원
- **위젯 표시 스타일**: 메뉴 글자 크기(`작게` / `보통` / `크게`), 배경 투명도(`불투명` / `약간 투명` / `반투명`)
- **데이터 동기화**: 자동 새로고침 주기(`3시간` / `6시간` / `12시간`), 마지막 수집 시각 확인, 전체 위젯 즉시 새로고침

---

## 3. 기술 스택 및 선정 근거

| 영역 | 기술 | 선정 근거 |
|---|---|---|
| **언어** | Kotlin (`2.0.21`) | Android 공식 권장 언어, Null-safety 및 Coroutines 기반 비동기 처리 |
| **위젯 UI** | Jetpack Glance (`1.1.1`) | XML `RemoteViews` 대비 선언적 Compose 문법으로 크기별 반응형 UI 유지보수가 용이하며, `SizeMode.Exact`로 실제 런처 크기 대응 |
| **네트워크** | OkHttp (`4.12.0`) | 연결/읽기 타임아웃 제어 및 안정적인 HTTPS GET 통신 |
| **HTML 파싱** | Jsoup (`1.18.3`) | 관리자 에디터로 작성된 비정형 HTML 테이블을 CSS 선택자로 안전하게 DOM 파싱 |
| **로컬 저장** | DataStore Preferences + Kotlinx Serialization | 1~3주 분량의 식단 캐시와 위젯 설정을 경량 JSON으로 저장(Room 대비 보일러플레이트 최소화) |
| **백그라운드 동기화** | WorkManager (`2.10.0`) | `NetworkType.CONNECTED` 제약 조건 하에 OS 배터리 최적화를 준수하며 주기적 갱신 유지 |
| **설정 UI** | Jetpack Compose + Material 3 | Glance와 동일한 Compose 컴파일러 기반으로 앱 설정 및 위젯 구성 화면 통일 |

---

## 4. 아키텍처 및 데이터 흐름

단일 모듈(`app`) 내 관심사 분리(Remote / Local / Repository / Worker / UI)를 적용해 가독성과 테스트 용이성을 확보했습니다.

```mermaid
flowchart LR
    Web["연암대 식단 페이지<br/>(SSR HTML)"] -->|OkHttp GET| Service["YonamMealService"]
    Service -->|HTML String| Parser["YonamMenuParser<br/>(Jsoup DOM 파싱)"]
    Parser -->|WeeklyMenuResult| Repo["MealRepository<br/>(Mutex 동기화 · 캐시 병합)"]
    Repo <-->|JSON Read/Write| Store["MealDataStore<br/>(Preferences DataStore)"]
    Worker["MealSyncWorker<br/>(WorkManager 주기 실행)"] -->|refreshCurrentWeek| Repo
    Store -->|Flow collectAsState| Widget["AmmealGlanceWidget<br/>(홈 화면 위젯 6종)"]
    Store <-->|설정 반영| App["MainActivity /<br/>WidgetConfigActivity"]
```

### 공식 식단 페이지 HTML 파싱 전략 (`YonamMenuParser`)
실제 학교 페이지 HTML 분석을 통해 확인한 구조적 특이사항을 파서에 반영했습니다.
1. **정적 SSR 응답**: 로그인·쿠키 없이 GET 요청으로 UTF-8 HTML을 수신하며, `firstWeekDay` / `lastWeekDay` 파라미터로 특정 주간 조회가 가능합니다.
2. **연도 보정**: 일별 테이블에는 `11/30`처럼 월/일만 표기되므로, 상단 `#firstWeekDay`~`#lastWeekDay` 범위와 대조해 연말/연초에도 정확한 `LocalDate`를 산출합니다.
3. **평일 2코스 / 주말 1코스 대응**: 월~금은 `rowspan="2"`로 2개 코스, 토~일은 1개 코스로 제공되므로 `<th>`의 `rowspan`을 추적해 코스 목록(`List<MealCourse>`)으로 분리합니다.
4. **비정형 DOM & 원산지 행 필터링**: 메뉴 텍스트가 `<div>`, `<p>`, 또는 `<td>` 직접 텍스트로 혼재되어 있어 `<td class="left">` 기준으로 추출하고, 하단 원산지(`쌀:국내산...`)·안내 문구 행 및 `*` 기호를 정제합니다.
5. **미등록 주간 처리**: `div.restaurant_menu`가 없고 `"등록된 내용이 없습니다."`가 반환되는 주간은 빈 목록으로 안전하게 처리합니다.

---

## 5. 프로젝트 디렉터리 구조

```text
AmmealWidget/
├── .gitignore
├── LICENSE                                  # CC BY-NC-SA 4.0 라이선스
├── README.md
├── build.gradle.kts / settings.gradle.kts
├── gradle/libs.versions.toml                # 의존성 버전 카탈로그
└── app/
    ├── build.gradle.kts                     # versionName = "1.0.0-alpha"
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml          # 권한, MainActivity, ConfigActivity, 위젯 6종 Receiver
        │   ├── res/
        │   │   ├── drawable/
        │   │   │   ├── ic_ammeal_logo.xml   # 암밀 SVG 도시락 로고 Vector Drawable
        │   │   │   └── ic_refresh.xml
        │   │   ├── values/strings.xml
        │   │   └── xml/                     # 위젯 프리셋 메타데이터 6종
        │   │       ├── ammeal_widget_info.xml (자유 크기 4×3)
        │   │       ├── ammeal_widget_2x2.xml
        │   │       ├── ammeal_widget_3x1.xml
        │   │       ├── ammeal_widget_4x1.xml
        │   │       ├── ammeal_widget_3x2.xml
        │   │       └── ammeal_widget_4x2.xml
        │   └── java/com/ammeal/widget/
        │       ├── AmmealApplication.kt     # AppContainer 초기화 및 WorkManager 예약
        │       ├── di/AppContainer.kt       # 수동 의존성 주입 컨테이너
        │       ├── data/
        │       │   ├── model/MealModels.kt  # DailyMenu, MealCache, AppSettings 등 모델
        │       │   ├── remote/
        │       │   │   ├── YonamMealService.kt
        │       │   │   └── YonamMenuParser.kt
        │       │   ├── local/
        │       │   │   └── MealDataStore.kt
        │       │   └── repository/
        │       │       └── MealRepository.kt
        │       ├── worker/
        │       │   └── MealSyncWorker.kt
        │       └── ui/
        │           ├── theme/AmmealColors.kt
        │           ├── main/MainActivity.kt
        │           ├── config/WidgetConfigActivity.kt
        │           └── widget/
        │               ├── AmmealGlanceWidget.kt
        │               ├── AmmealWidgetActions.kt
        │               └── AmmealWidgetReceiver.kt
        └── test/
            ├── java/com/ammeal/widget/data/remote/
            │   └── YonamMenuParserTest.kt   # 실제 학교 HTML 샘플 3종 단위 테스트
            └── resources/
                ├── yonam_meal.html          # 금주 식단 HTML 샘플
                ├── yonam_prev.html          # 전주 식단 HTML 샘플
                └── yonam_next.html          # 미등록 주간 HTML 샘플
```

---

## 6. 빌드, 테스트 및 설치 방법

### 사전 요구사항
- **JDK 17** 이상
- **Android SDK 35** (`platforms;android-35`, `build-tools;35.0.0`, `platform-tools`)
- 루트 경로에 `local.properties` 생성 (`sdk.dir=...` 설정, Git 추적 제외)

### 단위 테스트 실행
실제 연암대학교 식단 HTML 샘플 3종을 대상으로 파서 정확성을 검증합니다.
```bash
# Windows (PowerShell)
.\gradlew.bat testDebugUnitTest

# macOS / Linux
./gradlew testDebugUnitTest
```

### 디버그 APK 빌드 및 기기 설치
```bash
# 1. APK 빌드
.\gradlew.bat assembleDebug

# 2. 생성된 APK 경로
# app/build/outputs/apk/debug/app-debug.apk

# 3. USB 디버깅 연결 기기에 설치
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## 7. 사용 방법

1. **위젯 추가**: 스마트폰 홈 화면의 빈 공간을 길게 누른 뒤 **위젯 → 암밀 (AMMEAL)** 에서 원하는 크기(자유 크기, `2×2`, `3×1`, `4×1`, `3×2`, `4×2`)를 선택해 배치합니다.
2. **모드 선택**: 위젯 배치 시 열리는 설정 화면에서 **오늘의 식단** 또는 **주간 식단**을 선택한 후 `위젯 적용하기`를 누릅니다.
3. **위젯 조작**:
   - **새로고침 (`↻`)**: 최신 식단을 즉시 불러옵니다.
   - **식사 전환**: `아침` / `점심` / `저녁` 탭이나 배지를 눌러 원하는 끼니를 확인합니다.
   - **주간 이동**: 주간 모드에서 `◀ 이전` / `오늘` / `다음 ▶` 버튼으로 날짜를 이동합니다.
4. **세부 설정**: 앱 서랍에서 **암밀 (AMMEAL)** 앱을 실행하거나 위젯 좌측 상단 로고를 누르면 **테마(다크 모드), 자동 전환 시각, 글자 크기, 배경 투명도, 자동 갱신 주기**를 변경할 수 있습니다.

---

## 8. 라이선스 (License)

이 프로젝트는 **[Creative Commons 저작자표시-비영리-동일조건변경허락 4.0 국제 (CC BY-NC-SA 4.0)](https://creativecommons.org/licenses/by-nc-sa/4.0/)** 라이선스에 의해 보호받습니다. 자세한 내용은 [LICENSE](./LICENSE) 파일을 참고하세요.

- **재배포 가능**: 라이선스 조건을 준수하는 경우 자유롭게 복제 및 재배포할 수 있습니다.
- **원작자 표기 필수 (BY)**: 원작자 닉네임(`ammeal`)과 출처를 반드시 명시해야 합니다.
- **수익성 배포 금지 (NC)**: 원본 및 2차 창작물의 상업적·영리적 이용 및 유료 배포를 금지합니다.
- **동일조건변경허락 (SA)**: 본 프로젝트를 수정·개작한 2차 창작물 역시 동일한 `CC BY-NC-SA 4.0` 라이선스로 배포해야 합니다.
