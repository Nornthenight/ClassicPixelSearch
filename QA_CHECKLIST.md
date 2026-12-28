# Classic Pixel Search (v2.1.0) — Спецификация функций и Матрица QA / Регрессионных тестов

Документ описывает актуальную архитектуру **Classic Pixel Search v2.1.0** (`Android 17 QPR2+`, SDK `37.2`, `Material 3 Expressive`), реестр функций, обязательный чек-лист ручного и регрессионного тестирования и перечень автоматических модульных тестов.

---

## 1. Ключевые изменения в v2.1.0 (по сравнению с v2.0.0)

1. **Двойная замена дока для Android 17 QPR2+**:
   - Из-за ограничения `RoleManager.ROLE_SEARCH_ENGINE` белым списком Choice Screen на Android 17 QPR2+ реализована одновременная запись **двух** ключей `Settings.Secure`:
     - `selected_search_engine` → `com.pixel.classicsearch`
     - `search_global_search_activity` → `com.pixel.classicsearch/com.pixel.classicsearch.SearchTapActivity`
   - При изменении настроек через Shizuku выполняется безопасный перезапуск Pixel Launcher (`am force-stop com.google.android.apps.nexuslauncher`).
2. **Поддержка форков Shizuku и безопасный IPC**:
   - Определяются официальный Shizuku (`moe.shizuku.privileged.api`), **Shizuku+** (`af.shizuku.plus.api`), **Shizuku-Next** (`moe.shizuku.privileged.api.next`) и совместимые сборки (`com.rushiranpise.shizuku`).
   - Выполнение команд переведено на прямой массив аргументов (`Shizuku.newProcess(args)`) без `sh -c`, с параллельным чтением `stdout`/`stderr` на daemon-потоках и таймаутом `5 s`.
3. **Исправленный re-sync в `LauncherStateService` и дедупликация AccessibilityService**:
   - Убран мёртвый короткий выход `if (currentEngine == targetEngine) return`; на окне `2000 ms` через `LauncherEnginePolicy.computeSyncPlan(...)` проверяются оба ключа и сбрасывается кэш при отзыве прав или отключении переключателя.
   - `ServiceHelper` дедуплицирует полную и короткую формы имени компонента (`com.pixel.classicsearch/com.pixel.classicsearch.LauncherStateService` и `com.pixel.classicsearch/.LauncherStateService`).
   - `BootReceiver` использует `goAsync()` + фоновый поток; включение A11y убрано из UI-потока `MainActivity.updateStatusUi()`.
4. **Адаптивная высота виджета и Lock Screen**:
   - Высота внешней капсулы рассчитывается адаптивно в диапазоне `48–62 dp` (`WidgetGeometryHelper.resolveOuterHeightDp`) по `OPTION_APPWIDGET_MIN_HEIGHT` и `OPTION_APPWIDGET_SIZES`.
   - В `classic_search_widget_info.xml` добавлена категория `keyguard` для размещения на экране блокировки.
   - Удалены мёртвые ветки `ACTION_CONFIGURATION_CHANGED` / `ACTION_WALLPAPER_CHANGED` / `ACTION_LOCALE_CHANGED` из `ClassicSearchWidgetProvider.onReceive()` и 5 неиспользуемых `bg_*.xml`.
5. **Безопасная маршрутизация `SearchTapActivity`**:
   - Устранена бесконечная рекурсия `ACTION_WEB_SEARCH` на самого себя (`createSafeWebSearchIntent()` строго исключает собственный пакет и имеет HTTPS fallback `https://www.google.com/search`).
   - `tryStartCandidates()` проверяет `exported` и перехватывает `SecurityException` для каждого кандидата.
   - На API 33+ используется `VibrationAttributes.USAGE_TOUCH`; исправлен порядок вызова `overrideActivityTransition`.
6. **Исправление бага `28 dp` и атомарные сохранения в `WidgetPrefs`**:
   - Внедрена одноразовая миграция `corner_radius_migrated_v2`: после миграции пользователь может свободно выбрать и сохранить радиус `28 dp`.
   - Добавлен атомарный метод `WidgetPrefs.saveAll(...)`.
7. **Material 3 Expressive UI и 100% локализация**:
   - Тема `Theme.Material3Expressive.DynamicColors.DayNight.NoActionBar` (`material:1.14.0`), `Slider` вместо `SeekBar`, `MaterialAlertDialogBuilder`, семантические цвета `status_*` (day/night), полная локализация RU/EN без hardcoded строк, честный `txtDockStatus`, кнопки копирования ADB enable/restore.
8. **Сборка, безопасность и CI**:
   - Gradle `9.9.4`, AGP `9.5.3` (built-in Kotlin), Kotlin `2.5.0`, `compileSdk 37.2`, `targetSdk 37`, JDK 21 в CI, `network_security_config.xml`, `enableOnBackInvokedCallback="true"`, R8 ProGuard-правила для Shizuku, `checkReleaseBuilds = true`, поддержка подписанного релиза через `KEYSTORE_BASE64`.

---

## 2. Полный реестр функций

### Категория A: Интеграция с доком Pixel Launcher и Shizuku/ADB
| ID | Функция | Описание | Ожидаемое поведение |
|---|---|---|---|
| **DOCK-01** | Проверка `ROLE_SEARCH_ENGINE` | Вызов `RoleManager` при наличии роли | Безопасный статус без падений на Android 17 QPR2+ |
| **DOCK-02** | Определение Shizuku и форков | Проверка `moe.shizuku.privileged.api`, `af.shizuku.plus.api`, `moe.shizuku.privileged.api.next`, `com.rushiranpise.shizuku` | Кнопка корректно открывает установленный форк и запрашивает доступ |
| **DOCK-03** | Двойная подмена ключей | Запись `selected_search_engine` и `search_global_search_activity` через `ServiceHelper.applyDockReplacement` | Оба ключа установлены, Pixel Launcher перезапущен, док заменён без мерцания |
| **DOCK-04** | Честный статус дока | Чтение реального состояния через `ServiceHelper.getDockReplacementStatus` | Отображаются состояния: Role / Dual Keys / Partial / Disabled / Missing Permission |
| **DOCK-05** | Копирование ADB-команд | Кнопки «Копировать ADB» и «Копировать сброс» | В буфер попадают точные команды `buildAdbEnableCommand()` / `buildAdbRestoreCommand()` |
| **DOCK-06** | Восстановление и re-sync | `LauncherStateService` (окно `2000 ms`) и `BootReceiver` (`goAsync()`) | При внешнем сбросе ключа или перезагрузке оба ключа восстанавливаются только при включённом `replace_dock` |
| **DOCK-07** | Дедупликация AccessibilityService | Проверка и добавление `LauncherStateService` | Нет дубликатов при наличии полной или короткой записи компонента |

### Категория B: Зоны нажатия (Touch Targets) и защита от рекурсии
| ID | Элемент | Цель | Поведение по умолчанию | Возможности переназначения / проверка |
|---|---|---|---|---|
| **TAP-01** | Логотип Google «G» | `TARGET_LOGO` | Открытие Google App (`SearchActivity`) | При недоступности срабатывает `createSafeWebSearchIntent()` |
| **TAP-02** | Поисковая строка (капсула) | `TARGET_SEARCH` | Google Search / обработка query | Исключён self-loop на `SearchTapActivity`; fallback открывает `https://www.google.com/search` |
| **TAP-03** | Микрофон | `TARGET_MIC` | Голосовой поиск (`ACTION_VOICE_SEARCH`) | Переназначение на любое действие/приложение + смена иконки |
| **TAP-04** | Центральная кнопка | `TARGET_MIDDLE` | Gemini (`ACTION_GEMINI`) | Lens, AI Mode, ChatGPT, Perplexity, QR, браузеры, любое приложение |
| **TAP-05** | Правая кнопка | `TARGET_AI` | AI Mode (`ACTION_AI_MODE`, `udm=50`) | ChatGPT, Perplexity, QR, браузеры, любое приложение |
| **TAP-06** | QR-сканер и внутренние интенты | `ACTION_QR_SCANNER` | GMS Proxy → ZXing → Lens → Camera | `tryStartCandidates()` не падает на `SecurityException` и не зацикливается |

### Категория C: Визуальный движок, адаптивный виджет и Material 3 Expressive
| ID | Функция | Диапазон / режимы | Проверка |
|---|---|---|---|
| **UI-01** | Стили поверхности | Deep Ring, Pastel, Bold Accent, AMOLED Black | Корректная заливка и обводка 3-slice капсул |
| **UI-02** | Стили иконок | Adaptive Emerald, Dynamic Monet, Classic Color | Корректная палитра и 24 dp оптический стандарт |
| **UI-03** | Слайдеры Material 3 Expressive | Opacity `30–100%`, Outer Alpha `0–100%`, Gap `2–12 dp`, Radius `12–31 dp` | Живой предпросмотр при перетаскивании, атомарное `saveAll()` при отпускании |
| **UI-04** | Фикс радиуса `28 dp` | Одноразовая миграция `corner_radius_migrated_v2` | После миграции значение `28 dp` сохраняется и не сбрасывается на `31 dp` |
| **UI-05** | Адаптивная высота виджета | `48–62 dp` по `OPTION_APPWIDGET_MIN_HEIGHT` / `OPTION_APPWIDGET_SIZES` | Нет обрезания в доке `52–56 dp` и корректное отображение на планшетах |
| **UI-06** | Экран блокировки (`keyguard`) | `widgetCategory="home_screen|searchbox|keyguard"` | Виджет доступен и корректно отрисовывается на экране блокировки |
| **UI-07** | Авто-синхронизация Monet и тем | `WallpaperManager`, `theme_customization_overlay_packages`, `onConfigurationChanged` | Мгновенное обновление цветов при смене обоев и светлой/тёмной темы |
| **UI-08** | Локализация EN / RU | `values/strings.xml`, `values-ru/strings.xml`, `R.color.status_*` | Нет hardcoded строк и hex-цветов в `MainActivity.kt` и `activity_main.xml` |

### Категория D: Тактильный отклик (Haptics)
| ID | Функция | Режимы | Проверка |
|---|---|---|---|
| **HAP-01** | Переключатель Haptic | Вкл / Выкл | При выключении вибрация отсутствует |
| **HAP-02** | Стиль и атрибуты | `CLOCK_TICK` / `CONTEXT_CLICK` + `VibrationAttributes.USAGE_TOUCH` (API 33+) | Корректный тактильный отклик при тапах по док-виджету и предпросмотру |

---

## 3. Матрица регрессионного тестирования перед релизом

```text
[ ] БЛОК 1: Сборка, тесты и статический анализ
    [ ] ./gradlew testDebugUnitTest — все 27 тестов зелёные
    [ ] ./gradlew lintDebug — без критических ошибок
    [ ] ./gradlew assembleDebug и ./gradlew assembleRelease — успешная сборка APK (R8 enabled)

[ ] БЛОК 2: Интеграция с доком Android 17 QPR2+ и Shizuku/ADB
    [ ] Проверка статуса при отсутствии прав -> "Missing Permission" / "Нет разрешения"
    [ ] Определение Shizuku / Shizuku+ / Shizuku-Next и выдача WRITE_SECURE_SETTINGS
    [ ] Включение replace_dock -> записаны оба ключа, Pixel Launcher перезапущен, статус Dual Keys
    [ ] Отключение replace_dock -> оба ключа очищены, A11y не перевключается при открытии MainActivity
    [ ] Внешний сброс одного из ключей (через ADB) -> LauncherStateService восстанавливает его через ~2с
    [ ] Перезагрузка устройства -> BootReceiver восстанавливает оба ключа при включённом replace_dock
    [ ] Проверка кнопок копирования ADB enable и restore команд

[ ] БЛОК 3: Виджет (Home Screen, Dock, Lock Screen)
    [ ] Размещение в доке 52-56dp -> адаптивная высота без обрезания колец
    [ ] Размещение на рабочем столе и в ландшафте планшета -> ровные 3-slice радиусы
    [ ] Добавление виджета на экран блокировки (keyguard)
    [ ] Все 5 зон нажатия кликабельны, ID соответствуют widget_classic_search.xml

[ ] БЛОК 4: SearchTapActivity и отсутствие рекурсии
    [ ] Тап по G, строке поиска, микрофону, центральной и правой кнопкам
    [ ] Отключение/заморозка Google App -> поиск безопасно открывает внешний обработчик или HTTPS, без бесконечной петли
    [ ] Запуск QR-сканера и кастомного приложения без падений на SecurityException
    [ ] Проверка тактильного отклика (USAGE_TOUCH) на API 33+

[ ] БЛОК 5: Material 3 Expressive UI и WidgetPrefs
    [ ] Выбор радиуса скругления ровно 28dp -> после перезапуска приложения остаётся 28dp
    [ ] Слайдеры Opacity, Outer Alpha, Gap, Radius плавно обновляют предпросмотр и атомарно сохраняют виджет
    [ ] Проверка светлой и тёмной тем, динамических цветов Monet и русского/английского языков
    [ ] Проверка жеста Predictive Back (enableOnBackInvokedCallback)
```

---

## 4. Автоматические модульные тесты (27 тестов)

Запуск: `./gradlew testDebugUnitTest --stacktrace`

1. **`LauncherEnginePolicyTest` (11 тестов)**:
   - `resolveTargetEngine` / `resolveTargetGlobalSearchActivity` при включённом и выключенном `replace_dock`.
   - Защита от отката на стоковый Google Search при свайпах и быстром закрытии шторки.
   - `shouldUpdateEngine`, `shouldUpdateGlobalSearchActivity`, обнаружение частичного и полного дрейфа в `computeSyncPlan`, проверка `isDockActiveInSettings`.
2. **`ServiceHelperTest` (7 тестов)**:
   - Соответствие констант ключам Android 17 QPR2+ (`selected_search_engine`, `search_global_search_activity`).
   - Список пакетов Shizuku и Android 17-форков (`ShizukuHelper.KNOWN_SHIZUKU_PACKAGES`).
   - Формат команд `buildAdbEnableCommand()` и `buildAdbRestoreCommand()`.
   - `isAccessibilityComponentPresent()` и дедупликация `mergeAccessibilityService()` для полной и короткой форм.
   - Логика `DockReplacementStatus.isAnyActive`.
3. **`WidgetPrefsConstantsTest` (5 тестов)**:
   - Неизменность идентификаторов действий, префикса `app:` и индексов стилей.
   - Одноразовая миграция `28 dp → 31 dp` и свободное сохранение `28 dp` после миграции.
   - Ограничение радиуса в диапазоне `12–31 dp`.
4. **`WidgetGeometryHelperTest` (4 теста)**:
   - Оптический стандарт иконок строго `24 dp`.
   - Масштабирование пикселей по плотностям экранов.
   - Расчёт внутренних отступов `calculatePaddingDp`.
   - Адаптивная высота `resolveOuterHeightDp()` для компактных доков Pixel (`48–62 dp`).
