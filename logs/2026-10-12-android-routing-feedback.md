# Android: ранжирование маршрутов, единый ETA и feedback-вход

**Дата аудита:** 2026-10-12  
**Рабочая ветка:** `arena/f009fc52-logos-guide`  
**Локальный HEAD при проверке:** `27dfeca1ffaf38dc36ab7c7fa74fe970a7669f3c`  
**База ветки по Arena:** `394361783557c5e578ec05b6a20fe40541bcf436` (`main`)  
**Состояние ветки по Arena:** `pr_open`  
**Сборка/релиз:** не создавались; APK и экран на устройстве не проверялись.

## Цель и итог

Завершена доработка межэтажной навигации Android с ранжированием `rank_by_time`, согласованным начальным и оставшимся ETA, проверками связей дверей, синхронизацией SVG/сгенерированной карты и нативным входом в форму обратной связи. Добавлены локализованные строки, документация и unit-тесты. По решению пользователя Android `metersPerUnit` оставлен каноническим масштабом, а веб-метрики сайта приведены к нему по этажам. Рабочие изменения остались незакоммиченными; в этом продолжении не выполнялись commit/push и операции с PR.

### Маршрут и ETA

- Разрешённые варианты перехода теперь сравниваются по сумме оценочного времени ходьбы по обеим этажным ветвям и стоимости выбранной лестницы/лифта. Для оценки используются настройки скорости, этажные `metersPerUnit`, время построения и принятые в проекте фиксированные/«наплывные» доплаты. При совпадении времени остаются tie-breaker по длине пути и названию перехода.
- Первоначальная ETA и ETA оставшегося пути используют `SiteTransitionTimeEstimator`. Синтетическое 4-метровое межэтажное ребро сохраняется в метрике расстояния/прогресса, но вычитается из ходьбы; фиксированная стоимость перехода добавляется один раз и снимается после прохождения ребра.
- Для `LocalDateTime` при `minSdk=24` включено core-library desugaring. Добавлены тесты выбора лестницы, оценок в час пик, учёта остатка синтетического ребра и переходов после лестницы/лифта.

**Калибровка Android↔сайт приведена к выбранному масштабу.** По решению пользователя Android `metersPerUnit` оставлены без изменений: этаж 1 — `0.08332894`, этаж 2 — `0.08334442` м/SVG-единицу; Android продолжает использовать их для расстояний и преобразования оценки GPS-радиуса. `source-code-site-logos-guide-ru/src/map-routing.js` зеркально задаёт эти коэффициенты: одноэтажная метрика использует масштаб этажа, а межэтажный маршрут переводит каждую ветвь по её этажному масштабу и затем добавляет стоимость перехода. Прежняя формула сайта `9.8` SVG-единиц/м удалена. Тесты подтверждают формулы и сумму метров двух этажных ветвей. Это согласование численной калибровки, а не подтверждение геодезической точности планов; время и итоговая длина маршрутов сайта и приложения также зависят от геометрии и собственных правил маршрутизации.

### Геометрия и связи доступа

- Изменения в `rooms.json`, `navigation_graph.json`, четырёх SVG/reference-файлах и `GeneratedFloorMaps.kt` сохранены; генератор подтверждает соответствие runtime-карты исходным этажным SVG.
- Валидатор данных усилен: он проверяет, что маршрутный `nodeId` входит в список точек доступа, доступ находится на нужном этаже, связан с графовым ребром и соответствует комнате; обычный узел двери должен быть не дальше 1.5 SVG-единицы от контура.
- Проверены 47 точек доступа. Десять обычных дверей расположены со стороны коридора на границе/не дальше 0.7 единицы от полигона: `1_door_162`, `1_door_academic`, `2_door_214_east`, `2_door_214_west`, `2_door_228`, `2_door_209`, `2_door_224`, `2_door_217`, `2_door_229`, `2_door_222`. У каждой есть связь с коридорным узлом того же этажа; это пороги, поэтому одна лишь проверка «внутри полигона» не основание переносить координату. Они не перемещались в этой сверке.
- `room_hall_1` и шесть записей `room_stairs_*` ссылаются на узлы типа `hallway`/`stairs`, а не на обычные `door`-узлы; эти специальные точки доступа оставлены как есть и теперь отдельно проверяются валидатором.
- Связь `room_225` с `2_door_225_lab` подтверждена: `nodeId` и `doorNodeIds` совпадают.

### Feedback, About, навигация и локализация

- В About добавлен вход на нативный экран с кратким раскрытием обработки данных. Он передаёт во внешний обработчик только проверенный URL `https://logos-guide.ru/feedback` (HTTPS, точный хост и путь); встроенного WebView и сетевой отправки формы из приложения нет.
- Раскрытие сообщает, что сайт получает тип обращения, текст, сведения браузера и доступную страницу перехода; несохранённый текст/тип обращения сайт хранит в browser storage; контакт необязателен и требует согласия на сайте; GPS-координаты приложение не передаёт. После открытия URL браузером дальнейшая навигация уже находится вне контроля приложения.
- Экран feedback скрывает основную нижнюю/боковую навигацию и возвращается через системную/экранную кнопку Back. Добавлены ресурсы `values`, `values-en`, `values-ru` и unit-тесты политики URL.

## Проверки

| Команда/проверка | Результат |
|---|---|
| `python3 tools/validate_indoor_data.py` | Успешно: 2 этажа, 50 помещений, 102 узла, 106 рёбер, 3 закрытые области; 47 точек доступа прошли проверки связей/этажа/контура; проверены 34 официальных номера. Без маршрута остаются `room_144`, `room_161`, `room_232`, `room_233`, `room_observation_2`. |
| `python3 tools/generate_kotlin_floor_maps.py --check` | Успешно: этаж 1 — 79 контуров и 43 room-полигона; этаж 2 — 92 контура и 47 room-полигонов. |
| XML-разбор всех `app/src/main/res/values*/strings.xml` | Успешно: по 637 строк в базовом, английском и русском наборах; дублирующихся ключей нет. Все 530 уникальных ссылок `R.string` разрешаются в базовом наборе. |
| `node --test src/map-routing.test.js` (из `source-code-site-logos-guide-ru/`) | Успешно: 12/12 тестов; включая сверку констант с Android `navigation_graph.json`, метрики обоих этажных масштабов и суммирование межэтажных ветвей. Запуск на Node v22.22.3 без `node_modules`. |
| `python3 -m py_compile tools/validate_indoor_data.py tools/generate_kotlin_floor_maps.py` | Успешно. |
| `git diff --check` | Успешно, ошибок пробелов нет. |
| `./gradlew --no-daemon testDebugUnitTest`, `assembleDebug` | JVM/Android-сборка не проверены: в среде отсутствуют `java`, `javac`, `kotlinc` и системный `gradle`; предыдущий запуск Gradle завершился до конфигурации с `JAVA_HOME is not set and no 'java' command could be found in your PATH`. Unit-тесты, включая новые, не исполнены. |
| Визуальная проверка SVG | Не выполнена: `convert` не смог вызвать отсутствующий `rsvg-convert`; снимок приложения/устройства не делался. |

## PR и публикация

Состояние ветки по Arena — `pr_open`. Текущий read-only запрос `gh pr list --head arena/f009fc52-logos-guide --state open` вернул пустой список, поэтому проверенный номер PR в этом отчёте не указывается. Ранее сохранённая запись о PR #34 содержала временные метки, несовместимые с датой аудита и текущим статусом; она не используется как подтверждение текущего PR. В этом продолжении PR не открывался, не закрывался и не сливался; изменения не коммитились и не отправлялись через `git push`.

## Оставшиеся действия и ограничения

1. Получить JDK/Android toolchain и выполнить `./gradlew --no-daemon testDebugUnitTest`, `assembleDebug`, проверить desugaring/API 24–25 и поведение экранов на устройстве.
2. Провести визуальную проверку SVG и расположения дверей после появления SVG-рендерера; текущая геометрическая проверка статическая и не подтверждает фактические проёмы или проходимость.
3. Сохранять синхронность дублированных веб-констант `METERS_PER_UNIT` с Android `navigation_graph.json`; согласованная шкала не является полевой калибровкой, а скорость и модель стоимости переходов сайтов/приложения могут различаться.

## Откат

Изменения не закоммичены. Чтобы отбросить **весь** текущий незакоммиченный набор относительно локального HEAD, выполните в корне репозитория:

```bash
git restore --source=HEAD --worktree -- \
  app/build.gradle.kts \
  app/src/main/assets/navigation_graph.json app/src/main/assets/rooms.json \
  app/src/main/java/com/logos/navigator/navigation/SiteIndoorRouter.kt \
  app/src/main/java/com/logos/navigator/ui/MainViewModel.kt \
  app/src/main/java/com/logos/navigator/ui/NavigatorApp.kt \
  app/src/main/java/com/logos/navigator/ui/about/AboutScreen.kt \
  app/src/main/java/com/logos/navigator/ui/map/GeneratedFloorMaps.kt \
  app/src/main/java/com/logos/navigator/ui/map/MapScreen.kt \
  app/src/main/res/values-en/strings.xml app/src/main/res/values-ru/strings.xml app/src/main/res/values/strings.xml \
  app/src/test/java/com/logos/navigator/navigation/SiteIndoorRouterTest.kt \
  docs/FEATURES.md docs/JSON_DATA_GUIDE.md docs/SVG_MAPPING_RU.md \
  logs/INDEX.md \
  source-code-site-logos-guide-ru/src/map-routing.js source-code-site-logos-guide-ru/src/map-routing.test.js \
  maps_and_design/floors/floor_1.svg maps_and_design/floors/floor_2.svg \
  maps_and_design/map1lower.svg maps_and_design/map2lower.svg \
  tools/validate_indoor_data.py
rm -f \
  app/src/main/java/com/logos/navigator/navigation/SiteTransitionTimeEstimator.kt \
  app/src/main/java/com/logos/navigator/ui/feedback/FeedbackScreen.kt \
  app/src/main/java/com/logos/navigator/ui/feedback/FeedbackUrlPolicy.kt \
  app/src/test/java/com/logos/navigator/navigation/SiteTransitionTimeEstimatorTest.kt \
  app/src/test/java/com/logos/navigator/ui/feedback/FeedbackUrlPolicyTest.kt \
  logs/2026-10-12-android-routing-feedback.md
```

Это удалит также предшествующие незакоммиченные изменения SVG/карты/маршрутизатора, поэтому выполнять только если требуется отбросить весь рабочий набор, а не отдельную часть.
