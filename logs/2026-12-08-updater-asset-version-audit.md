# Аудит обнаружения обновлений по APK asset

- **Дата аудита:** `2026-12-08` (UTC).
- **Ветка:** `arena/f009fc52-logos-guide`.
- **База исправления:** merge PR #33, `40b61f89e75c039cb2ac069172864dfd3821b281`.
- **Исправление кода:** `e5ab8cfabfbdca8a1abe9f8751ddddaeee19d52b`.
- **Объём:** статический аудит цепочки проверки и загрузки обновления, её тестов и CI, сверка фактической metadata GitHub Release; дополнительно — просмотренные в ходе этой задачи main/data/navigation/GPS-классы и соответствующие unit-тесты. Проверка UI на устройстве не выполнялась.

## Подтверждённая находка

GitHub `releases/latest` возвращает tag `release`, который не является версией. Единственный опубликованный asset — `logos-guide-1.0.0-opendoors.apk` (дополнительно API показывает provenance asset `.intoto.jsonl`). До исправления `AppUpdateRepository.findLatestUpdate()` сразу передавал tag в `isNewerVersion()` и возвращал `null`, если числовое сравнение не проходило; список assets ещё не читался. `AppUpdateViewModel` трактовал `null` как «Установлена последняя версия». Поэтому при неверсийном tag новая версия внутри APK могла быть пропущена и пользователю показывался вводящий в заблуждение результат.

Это не означает, что текущий старый APK нужно предлагать владельцу исходной версии `1.1.0-release`: его `1.0.0-opendoors` действительно старее. Дефект заключался в невозможности обнаружить будущий более новый APK, опубликованный под неверсийным tag. Запланированная `1.0.1-release` также ниже текущих числовых компонентов `1.1.0`; updater намеренно не выполняет downgrade.

## Исправление и тесты

- В `VersionComparison.kt` добавлено чистое разрешение версии APK: versioned tag принимает только один asset с точным ожидаемым именем; non-versioned tag использует только единственный APK asset с корректным `logos-guide-<major>.<minor>.<patch>[-suffix].apk` именем.
- Отсутствующая, невалидная или неоднозначная metadata приводит к ошибке проверки, а не к ложному сообщению об актуальности. Provenance sidecar не совпадает с APK-шаблоном и не считается вторым APK.
- `AppUpdateRepository` сначала находит валидный APK asset и сравнивает его версию; прежние HTTPS/path, size, package name и versionName проверки загрузки сохранены.
- В `VersionComparisonTest.kt` покрыты versioned и non-versioned tags, новая и старая версия из APK имени, отсутствующий/неподходящий asset, несколько кандидатов и дубликаты имени.
- В `AGENTS.md` обновлено описание фактического поведения updater.
- `versionName` сравнивается по трём числовым компонентам, suffix игнорируется; `versionCode`, подпись и digest по-прежнему не сравниваются. Это известное ограничение существующей реализации, не изменявшееся в этом исправлении.
- Не менялись версия приложения, release workflow, APK, подпись, граф навигации или пользовательские функции.

## Объём статического просмотра

Проверены цепочка updater (`AppUpdateRepository`, `AppUpdateViewModel`, сравнение версий и его UI-вызов в `NavigatorApp`), проверка загружаемого APK, release/build workflow, Gradle version configuration, соответствующий unit-test класс и фактическая metadata GitHub Release. В других просмотренных частях репозитория затронуты/перепроверены `MainActivity`, `MainViewModel`, модели, Room database/DAO, repositories, DataStore, favorites ViewModel, навигационные расчёты, GPS accuracy/location services и их unit-тесты; также проверены XML-настройки backup/FileProvider и Python-валидаторы/генератор карты. В просмотренном коде не подтверждено другого дефекта, требующего отдельного исправления в этом PR. Это статическое чтение исходников, не формальное доказательство отсутствия всех дефектов.

## Проверки

### Локально выполнено

- `python3 -m compileall -q tools` — успешно.
- `python3 tools/validate_indoor_data.py` — успешно: 2 этажа, 47 помещений, 101 узел, 105 рёбер, 3 закрытые области; проверены 34 официальных номера. Валидатор отдельно сообщает 5 помещений без подтверждённой геометрии/маршрутизации: `room_144`, `room_161`, `room_232`, `room_233`, `room_observation_2`.
- `python3 tools/generate_kotlin_floor_maps.py --check` — успешно; Kotlin Canvas/Path синхронизирован с SVG (77/91 контуров и 41/46 полигонов помещений).
- `git diff --check` и `git diff HEAD^ HEAD --check` — успешно.
- Проверены `git status`, текущая ветка/base, staged/unstaged diff и сохранённый `stash@{0}`. Существующий пользовательский stash не применялся и не удалялся.

### Android и GitHub CI

- `./gradlew --no-daemon testDebugUnitTest` — локально не стартовал: в среде нет `java` и `JAVA_HOME`.
- `./gradlew --no-daemon assembleDebug` и `./gradlew --no-daemon assembleRelease` — локально не стартовали по той же причине; `ANDROID_HOME` и `ANDROID_SDK_ROOT` не заданы. Это не ошибки компиляции.
- Для PR #34 GitHub Actions на code commit `e5ab8cfabfbdca8a1abe9f8751ddddaeee19d52b`: `build` — **SUCCESS**, [run 48049720159](https://github.com/GoShadowS/logos-guide/actions/runs/48049720159); `validate` — **SUCCESS**, [run 48049720160](https://github.com/GoShadowS/logos-guide/actions/runs/48049720160). Android build workflow выполняет unit-тесты, Debug/Release сборки и проверку APK metadata.
- Исторические CI и локальные Python-проверки не являются тестом на устройстве. Приложение/установщик и реальное обновление на Android-устройстве не запускались.

## PR и merge

- Предшествующий PR #33 — документационная методическая ревизия, **MERGED**; merge commit `40b61f89e75c039cb2ac069172864dfd3821b281`.
- PR #34 — [исправление updater](https://github.com/GoShadowS/logos-guide/pull/34), head code commit `e5ab8cfabfbdca8a1abe9f8751ddddaeee19d52b`, base `40b61f89e75c039cb2ac069172864dfd3821b281`. На момент подготовки этой записи PR открыт, checks указанного code commit прошли, review и review requests не было; merge ещё не выполнялся. В этот PR также входит только документационная правка настоящего отчёта и индекса; перед слиянием необходимо дождаться проверок обновлённого PR head. Не считать его слитым до повторной проверки GitHub.

---

Результат: подтверждённый дефект non-versioned release tag исправлен с unit-тестами; ограничение среды — отсутствие JDK/Android SDK для локального Gradle, компенсированное успешными PR checks. APK, выпуск и runtime-проверки не выполнялись.
