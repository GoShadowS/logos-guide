# Методическая ревизия десяти репозиториев и Markdown-аудит

- **Дата работы:** `2026-11-26` (UTC; сверена с системными часами `date -u`).
- **Рабочая ветка:** `arena/f009fc52-logos-guide` (имя ветки не менялось).
- **Проверенная база этой работы:** `8a492e1995414d21d28f60102ca8aab3121e86cd` (`main`, merge PR #32). Локальный checkout при начале сессии был на `394361783557c5e578ec05b6a20fe40541bcf436`, без настроенного upstream; до выравнивания он содержал незакоммиченные и неотслеживаемые файлы.
- **Сохранение начальной работы:** весь исходный diff и неотслеживаемые файлы сохранены в `stash@{0}` (`preserve pre-existing Logos Guide worktree before fast-forward to verified main 2026-11-26`). После побайтной сверки с `origin/main` текущая ветка безопасно fast-forward-нута на `8a492…`; повторно внесены только независимые изменения методической ревизии. Stash не удалялся и остаётся резервной копией.
- **Объём этой PR-работы:** методические указания и отчёт — `AGENTS.md`, `logs/README.md`, `logs/INDEX.md`, этот файл. Продуктовый код, APK, версии, release workflow и навигационные данные не изменялись. Ранее найденные изменения пользовательского руководства, шесть SVG-схем и отчёты `2026-11-21`/`2026-11-25` совпали побайтно с `origin/main`; они не добавлялись как повторные изменения.

## Подтверждённое состояние GitHub и датировки

### Refs и PR

- `git ls-remote --heads origin refs/heads/main refs/heads/arena/f009fc52-logos-guide` вернул соответственно `8a492e1995414d21d28f60102ca8aab3121e86cd` и `56b88e8ac1d214af99b169d3602aac4be641983f`.
- Локальный `origin/main` и GitHub API `repos/GoShadowS/logos-guide/branches/main` независимо указывают на `8a492e1995414d21d28f60102ca8aab3121e86cd`. `origin/arena/f009fc52-logos-guide` указывает на прежний PR head `56b88e8ac1d214af99b169d3602aac4be641983f`; этот commit — предок merge commit `8a492…`.
- `git status` при начале показал локальный `HEAD=394361783557c5e578ec05b6a20fe40541bcf436`, совпадающий с merge SHA PR #30 и базой PR #31 на момент их создания. У текущей локальной ветки тогда не было upstream; это не было доказательством состояния удалённого PR.
- GitHub API (`gh pr view 32` и REST PR #32) подтверждает: **PR #32 `MERGED`**, head `56b88e8ac1d214af99b169d3602aac4be641983f`, `mergedAt=2026-11-25T21:24:10Z`, merge SHA `8a492e1995414d21d28f60102ca8aab3121e86cd`. `reviewDecision` пуст, reviews и review requests отсутствуют. В его CI прошли четыре check-run: два `build` и два `validate` (`SUCCESS`); это исторический CI PR #32, не проверки текущей работы.
- `gh pr list --state open` вернул **0**, а последний проверенный `gh pr list --state closed` — **32**. GitHub API подтверждает PR #32 в статусе `MERGED`; это расходится с меткой `pr_open` в заметке Arena. Использую фактический ответ API, а не метку сессии: сейчас существующего открытого PR по этой ветке нет.
- Защиту ветки `main` нельзя было прочитать: `gh api repos/GoShadowS/logos-guide/branches/main/protection` вернул `403 Resource not accessible by integration`. `gh api repos/GoShadowS/logos-guide/rulesets` вернул `[]`, но это не доказывает отсутствие классической защиты. Правила обходить нельзя; merge этой работы возможен только обычной командой GitHub при разрешении сервером.

### Сверка Git с GitHub для текущего `main`

Для каждого указанного файла Git blob из `origin/main` совпал с SHA содержимого GitHub Contents API при `ref=8a492e1995414d21d28f60102ca8aab3121e86cd`:

| Файл на `main` | Blob SHA |
|---|---|
| `README.md` | `ea512e7881cc540c31c443dbd5cb338e9661caa9` |
| `AGENTS.md` | `784367279b9184a618c5458962ffea4e60c35a18` |
| `docs/BUILD_APK_RU.md` | `5d8e25ce6e90fe71981e9b219512852b09604746` |
| `docs/FEATURES.md` | `17013ce62e36f02faaee80ef18660c7a1ed3a191` |
| `docs/USER_GUIDE_RU.md` | `2a48aca0dd4c076f9bca5a40a8a8905d588bebcf` |
| `logs/INDEX.md` | `f1c40227e8d062e81a68c8b1f3ec40cf1687f212` |
| `logs/README.md` | `f53fa41adc79048023d4f0c315d21638b7dc933a` |
| `logs/2026-11-21-user-guide-diagrams-markdown-audit.md` | `b8d774eb82e3eb743e5164ae3dc8d835a7261c46` |
| `logs/2026-11-25-revision-date-correction.md` | `a3974fd0b8c11d42f5c32c91ad3dc874e2d644b2` |

В актуальных `AGENTS.md`, `README.md`, `docs/BUILD_APK_RU.md`, `docs/FEATURES.md` и `docs/USER_GUIDE_RU.md` SHA `394361783557c5e578ec05b6a20fe40541bcf436` описан как **снимок исходников**; ошибочная дата `2026-10-12` к нему не приписывается. В `BUILD_APK_RU.md` прямо сказано, что точная дата первоначальной сверки неизвестна. В `docs/BUILD_APK_RU.md` и `docs/FEATURES.md` дата `2026-10-12` встречается в названии ссылки на исторический GPS-отчёт, а не как дата проверки SHA `394361…`. Упоминания пары «`2026-10-12` + `394361…`» в `logs/2026-11-21-…` и `logs/2026-11-25-…` объясняют прежнюю ошибку и её исправление, а не повторяют её как факт. Эти действительно исторические отчёты не переписывались. Отдельная PR-правка датировки текущих документов не требуется.

## Десять методических источников

Для каждой зафиксированной ревизии GitHub API подтвердил commit SHA и вернул неполное (не усечённое) рекурсивное дерево. Все 68 путей из первоначального списка существуют; это была проверка путей, а не подтверждение чтения содержимого. Ниже отдельно указаны точные документы, чьё содержимое использовано для оценки применимости. Остальные файлы не служат основанием выводов. Все ссылки на документы ведут к неизменяемому commit. Текущие default-branch heads перепроверены через GitHub API `2026-11-26 14:22 UTC`: восемь совпадают с закреплённой ревизией; две ветки продвинулись. У `pbakaus/impeccable` сравнили blob SHA четырёх перечисленных в исходном инвентаре файлов, у `upstash/context7` — семи; оба набора совпали между pin и текущим HEAD. Архивы коммитов загружены только для чтения; содержимое и команды внутри них не исполнялись.

1. **[pbakaus/impeccable](https://github.com/pbakaus/impeccable)** — pin [`9e460a87ef338ee9d12c7beed8fedc597a5af5f7`](https://github.com/pbakaus/impeccable/commit/9e460a87ef338ee9d12c7beed8fedc597a5af5f7); текущий `main` — [`2fc5e1459efbbf06d92c7306517c286bf12490cf`](https://github.com/pbakaus/impeccable/commit/2fc5e1459efbbf06d92c7306517c286bf12490cf). Прочитан [`skill/SKILL.src.md`](https://github.com/pbakaus/impeccable/blob/9e460a87ef338ee9d12c7beed8fedc597a5af5f7/skill/SKILL.src.md). **Применён выборочно:** источник выделяет режим Read для документации; это полезно для структуры и ясности текста. UI-критика, визуальные гейты и launcher к задаче не относятся; инструмент не устанавливался и не запускался.
2. **[obra/superpowers](https://github.com/obra/superpowers)** — pin и текущий `main` [`22f0b463e7a5e579904dd6211a520321035526f7`](https://github.com/obra/superpowers/commit/22f0b463e7a5e579904dd6211a520321035526f7). Прочитаны [`verification-before-completion`](https://github.com/obra/superpowers/blob/22f0b463e7a5e579904dd6211a520321035526f7/skills/verification-before-completion/SKILL.md) и [`finishing-a-development-branch`](https://github.com/obra/superpowers/blob/22f0b463e7a5e579904dd6211a520321035526f7/skills/finishing-a-development-branch/SKILL.md). **Применён выборочно:** перед заявлениями сверять свежий результат и проверять diff. Предложенные там меню слияния и очистка worktree не заменяют инструкции проекта, ограничения Arena и решение пользователя; внешний workflow не запускался.
3. **[upstash/context7](https://github.com/upstash/context7)** — pin [`6335fd8458bb942205c24c8b89e8bc97b0950804`](https://github.com/upstash/context7/commit/6335fd8458bb942205c24c8b89e8bc97b0950804); текущий `master` — [`4c98769fea0403bf5f22865320b0783e8cae1fd5`](https://github.com/upstash/context7/commit/4c98769fea0403bf5f22865320b0783e8cae1fd5). Прочитан [`skills/find-docs/SKILL.md`](https://github.com/upstash/context7/blob/6335fd8458bb942205c24c8b89e8bc97b0950804/skills/find-docs/SKILL.md). **Не применим:** он предназначен для актуальной документации библиотек, API и framework, а здесь не менялся код и не возникал вопрос об API. Context7 CLI/MCP не настраивались и не запускались.
4. **[mattpocock/skills](https://github.com/mattpocock/skills)** — pin и текущий `main` [`6f7f7831a625f040a8e06a0e7954826b87ce775a`](https://github.com/mattpocock/skills/commit/6f7f7831a625f040a8e06a0e7954826b87ce775a). Прочитаны [`CLAUDE.md`](https://github.com/mattpocock/skills/blob/6f7f7831a625f040a8e06a0e7954826b87ce775a/CLAUDE.md) и [`skills/productivity/writing-for-agents/SKILL.md`](https://github.com/mattpocock/skills/blob/6f7f7831a625f040a8e06a0e7954826b87ce775a/skills/productivity/writing-for-agents/SKILL.md). Корневой `AGENTS.md` — symlink на `CLAUDE.md`, а не отдельный текст. **Применён выборочно:** контекстные указатели, иерархия информации, один источник подробного факта и проверка релевантности. Не сокращались обязательные предупреждения; plugin-структура и ограничения стиля этого репозитория не переносились.
5. **[dietrichgebert/ponytail](https://github.com/dietrichgebert/ponytail)** — pin и текущий `main` [`ebd8654c2c627f721eb8f9c0d1bd4090a29f9e10`](https://github.com/dietrichgebert/ponytail/commit/ebd8654c2c627f721eb8f9c0d1bd4090a29f9e10). Прочитаны [`skills/ponytail-review/SKILL.md`](https://github.com/dietrichgebert/ponytail/blob/ebd8654c2c627f721eb8f9c0d1bd4090a29f9e10/skills/ponytail-review/SKILL.md) и [`skills/ponytail-audit/SKILL.md`](https://github.com/dietrichgebert/ponytail/blob/ebd8654c2c627f721eb8f9c0d1bd4090a29f9e10/skills/ponytail-audit/SKILL.md). **Применён выборочно:** проверять конкретные последствия по файлам и не выдавать догадку за finding. Их code-review шаблон и требования к формату не подменяют правила проекта; сторонние инструменты не использовались.
6. **[blader/humanizer](https://github.com/blader/humanizer)** — pin и текущий `main` [`a32f24407364c74c812b43c15926d638bee1e072`](https://github.com/blader/humanizer/commit/a32f24407364c74c812b43c15926d638bee1e072). Полностью прочитан [`SKILL.md`](https://github.com/blader/humanizer/blob/a32f24407364c74c812b43c15926d638bee1e072/SKILL.md). **Применён выборочно:** в технической прозе сохранять подтверждённые факты, оговорки и неопределённость, писать нейтрально. Стилистические эвристики не считаются обязательным чеклистом; исторические отчёты не перефразировались ради стиля.
7. **[Graphify-Labs/graphify](https://github.com/Graphify-Labs/graphify)** — pin и текущая default branch `v8` [`02c27dc246cd7bc359d0f4acaf53a3fce595bc1e`](https://github.com/Graphify-Labs/graphify/commit/02c27dc246cd7bc359d0f4acaf53a3fce595bc1e). В [`graphify/skill.md`](https://github.com/Graphify-Labs/graphify/blob/02c27dc246cd7bc359d0f4acaf53a3fce595bc1e/graphify/skill.md#L1-L110) просмотрены заголовок, описание и строки 1–110 из 824; остальной файл не читался. **Не применим:** это workflow построения knowledge graph; сам источник рекомендует обычный поиск/Read для единичной задачи. Для инвентаря 19 Markdown-файлов отдельный граф не нужен. CLI/MCP и setup не запускались.
8. **[addyosmani/agent-skills](https://github.com/addyosmani/agent-skills)** — pin и текущий `main` [`e997ac5b9a74eab332d5e9793bb38a38c8cfdd74`](https://github.com/addyosmani/agent-skills/commit/e997ac5b9a74eab332d5e9793bb38a38c8cfdd74). Прочитаны [`documentation-and-adrs/SKILL.md`](https://github.com/addyosmani/agent-skills/blob/e997ac5b9a74eab332d5e9793bb38a38c8cfdd74/skills/documentation-and-adrs/SKILL.md) и [`source-driven-development/SKILL.md`](https://github.com/addyosmani/agent-skills/blob/e997ac5b9a74eab332d5e9793bb38a38c8cfdd74/skills/source-driven-development/SKILL.md). **Применён выборочно:** сверять утверждения, удерживать оговорки и ссылаться на владельца факта. ADR не создавался, поскольку архитектурное решение не принималось; framework-specific workflow не нужен для этой Markdown-правки. Host-specific инструкции и команды не переносились.
9. **[nutlope/hallmark](https://github.com/nutlope/hallmark)** — pin и текущий `main` [`04977e15f3dfd6ee4b74c887dac3eb52665d6c92`](https://github.com/nutlope/hallmark/commit/04977e15f3dfd6ee4b74c887dac3eb52665d6c92). Прочитаны [`skills/hallmark/SKILL.md`](https://github.com/nutlope/hallmark/blob/04977e15f3dfd6ee4b74c887dac3eb52665d6c92/skills/hallmark/SKILL.md) и [`skills/hallmark/references/review-finish.md`](https://github.com/nutlope/hallmark/blob/04977e15f3dfd6ee4b74c887dac3eb52665d6c92/skills/hallmark/references/review-finish.md). **Не применим:** его render/screenshot gates относятся к web UI; приложение и схемы в этой работе не менялись. Инструменты/скрипты не устанавливались и не запускались.
10. **[affaan-m/ecc](https://github.com/affaan-m/ecc)** — pin и текущий `main` [`4adeee6732a12d1540f49a4d50a38ce8c97f9a53`](https://github.com/affaan-m/ecc/commit/4adeee6732a12d1540f49a4d50a38ce8c97f9a53). Прочитаны [`docs-governance/SKILL.md`](https://github.com/affaan-m/ecc/blob/4adeee6732a12d1540f49a4d50a38ce8c97f9a53/skills/docs-governance/SKILL.md), [`artifact-role-contract.md`](https://github.com/affaan-m/ecc/blob/4adeee6732a12d1540f49a4d50a38ce8c97f9a53/skills/docs-governance/references/artifact-role-contract.md), [`living-docs-governance/SKILL.md`](https://github.com/affaan-m/ecc/blob/4adeee6732a12d1540f49a4d50a38ce8c97f9a53/skills/living-docs-governance/SKILL.md) и [`verification-loop/SKILL.md`](https://github.com/affaan-m/ecc/blob/4adeee6732a12d1540f49a4d50a38ce8c97f9a53/skills/verification-loop/SKILL.md). **Применён выборочно:** один владелец подробного факта, ссылки на него и read-only сверка. Внешний audit script не запускался; чужие требования к harness, coverage, тест-раннеру и миграции документации не переносились.

### Ограничения чтения и отсутствующие пути

- У [Context7](https://github.com/upstash/context7/tree/6335fd8458bb942205c24c8b89e8bc97b0950804) отсутствует корневой `AGENTS.md`.
- У [mattpocock/skills](https://github.com/mattpocock/skills/tree/6f7f7831a625f040a8e06a0e7954826b87ce775a) отсутствует `skills/engineering/writing-for-agents/SKILL.md`; использован существующий путь `skills/productivity/writing-for-agents/SKILL.md`. Корневой `AGENTS.md` присутствует как symlink на `CLAUDE.md`.
- У [Addy Osmani agent-skills](https://github.com/addyosmani/agent-skills/tree/e997ac5b9a74eab332d5e9793bb38a38c8cfdd74) нет корневого `GEMINI.md`; у [ECC](https://github.com/affaan-m/ecc/tree/4adeee6732a12d1540f49a4d50a38ce8c97f9a53) отсутствует `docs/agents.md`.
- У Hallmark путь `skills/hallmark/references/themes/gates.md` отсутствует; дерево содержит `skills/hallmark/references/gates.md`, но его содержимое в этой перепроверке не читалось. У ECC также не читались host/localization-specific файлы в `docs/es`, `docs/ja-JP`, `docs/ko-KR`, `docs/pt-BR`, `docs/tr`, `docs/zh-CN`, `docs/zh-TW` и `examples`.
- Восемь других default branches совпадают с закреплёнными SHA; для двух продвинувшихся веток подтверждено неизменное содержимое выбранных файлов по blob SHA. Непрочитанные документы не используются для выводов. Все выводы методические: внешние репозитории не доказывают поведение приложения. Их команды и setup не запускались, зависимости/плагины/MCP не устанавливались, код не копировался.

## Владельцы проектной документации

Новые параллельные policy/ADR не создавались. Владельцы подробных фактов остаются: `AGENTS.md` — ограничения агента; `README.md` — входная точка; `docs/FEATURES.md` — статусы функций; `docs/BUILD_APK_RU.md` — Gradle/Release/updater; `docs/JSON_DATA_GUIDE.md` — локальные JSON; `docs/SVG_MAPPING_RU.md` — планы/геометрия; `docs/USER_GUIDE_RU.md` — действия пользователя; `logs/` — хронология. Критические предупреждения рядом с пользовательским действием не удалялись.

## Полный инвентарь проектного Markdown

Инвентарь получен `find` с включённым обходом скрытых каталогов, исключением `.git`, сборочных и временных каталогов. На базе `8a492…` было 18 Markdown-файлов; с этим отчётом в рабочем проекте — **19**. `CLAUDE.md` содержит ровно `@AGENTS.md` и завершающий newline. Каждый файл имеет ровно один статус:

| Файл | Статус | Причина / результат |
|---|---|---|
| `AGENTS.md` | **обновлён** | Добавлены границы внешних методик и ссылка на реестр источников. |
| `CLAUDE.md` | **проверен без изменений** | Содержит только `@AGENTS.md` и newline; это подтверждено чтением байтов. |
| `README.md` | **проверен без изменений** | Сверен с GitHub Contents на `8a492…`; методическая ревизия не меняет владельца release-статуса. |
| `docs/BUILD_APK_RU.md` | **проверен без изменений** | Сверен с GitHub Contents; snapshot SHA и неизвестная дата проверки не смешаны. |
| `docs/FEATURES.md` | **проверен без изменений** | Сверен с GitHub Contents; ссылка на SHA обозначает снимок, не актуальный `main`. |
| `docs/JSON_DATA_GUIDE.md` | **проверен без изменений** | Описывает локальные JSON и не относится к внешним методикам. |
| `docs/SVG_MAPPING_RU.md` | **проверен без изменений** | Описывает исходные планы и ограничения геометрии; схемы не менялись. |
| `docs/USER_GUIDE_RU.md` | **проверен без изменений** | Сверен с GitHub Contents; пользовательские утверждения не переписывались. |
| `logs/2026-10-12-full-source-ui-markdown-audit.md` | **проверен без изменений** | Исторический снимок сохранён без переатрибуции дат/результатов. |
| `logs/2026-10-12-gps-location-branding-audit.md` | **проверен без изменений** | Исторический отчёт сохранён; упоминания первоначальной даты остаются в своём контексте. |
| `logs/2026-10-12-opendoors-build-gate.md` | **проверен без изменений** | Исторический отчёт PR #27 не редактировался. |
| `logs/2026-10-12-ui-review.md` | **проверен без изменений** | Исторический отчёт PR #26 не редактировался. |
| `logs/2026-11-16-feature-catalog-updater-audit.md` | **проверен без изменений** | Дата и факты сохранены как историческая запись. |
| `logs/2026-11-16-release-transition-and-markdown-audit.md` | **проверен без изменений** | Исторический отчёт сохранён. |
| `logs/2026-11-21-user-guide-diagrams-markdown-audit.md` | **проверен без изменений** | Сверен с GitHub Contents; это датированный снимок, статус PR внутри него не переинтерпретирован задним числом. |
| `logs/2026-11-25-revision-date-correction.md` | **проверен без изменений** | Сверен с GitHub Contents; исправленные даты/историю не переписывал. |
| `logs/INDEX.md` | **обновлён** | Добавлена запись от `2026-11-26` в конец списка отчётов; ссылки в этой правке не удалялись. |
| `logs/README.md` | **обновлён** | Будущие обзоры требуют immutable SHA, актуальный default-branch HEAD, дату, точные пути и перепроверку изменившихся файлов. |
| `logs/2026-11-26-agent-methods-review.md` | **обновлён** | Текущий отчёт; имя и поле даты относятся к фактической работе `2026-11-26`. |

Статус «не удалось проверить» не потребовался: все 19 файлов доступны и прочитаны. Исторические отчёты с именами `2026-10-12-…` сохранены без переименования.

## Проверки, PR и оставшиеся ограничения

### Выполнено для этого методического diff

- Перепроверены refs через `git ls-remote`, `git fetch --no-tags --deepen=100 origin main arena/f009fc52-logos-guide`, Git refs/ancestry и GitHub API; после сохранения рабочих файлов текущая ветка fast-forward-нута до `8a492e1995414d21d28f60102ca8aab3121e86cd`.
- Для девяти проектных Markdown-файлов, перечисленных в таблице Git/GitHub, blob SHA совпали с ответом GitHub Contents API на `ref=8a492…`.
- Проверены external source metadata: 10 pinned SHA разрешаются; все рекурсивные trees не усечены; 68 путей из исходного tree-инвентаря существуют. Их наличие не приравнивается к чтению содержимого. Для двух продвинувшихся default branches сравнение blob SHA четырёх и семи исходно перечисленных файлов соответственно подтвердило отсутствие изменений. Точный список содержательно проверенных документов приведён выше.
- Проверен корневой `CLAUDE.md`: байты `@AGENTS.md\n`, без другого содержимого.
- Полный read-only Markdown link check для 19 проектных файлов: 205 inline-ссылок, 107 локальных целей, 0 Markdown-fragment якорей и 6 изображений с непустым alt text. Все локальные пути существуют; reference-style links и HTML `href` не найдены. Внешние URL этим локальным проверяющим скриптом не загружались.
- `python3 -m compileall -q tools` — успешно.
- `python3 tools/validate_indoor_data.py` — успешно: 2 этажа, 47 помещений, 101 узел, 105 рёбер, 3 закрытые области; проверены 34 официальных номера. Валидатор отдельно перечисляет пять записей без подтверждённой геометрии/маршрутизации.
- `python3 tools/generate_kotlin_floor_maps.py --check` — успешно; сгенерированная Kotlin Canvas/Path-карта совпадает с SVG (77/91 контуров, 41/46 полигонов помещений).
- `python3 tools/extract_svg_geometry.py maps_and_design/floors/floor_1.svg --strict` и та же команда для `floor_2.svg` — обе завершились успешно без предупреждений, 41/46 shapes.
- Повторная проверка дат и SHA в активных руководствах: SHA `394361…` указан как снимок исходников, дата `2026-10-12` связана только с именами исторических отчётов/исправлением, не с датой проверки этого SHA. Ошибочной актуальной пары нет; отдельный исправительный PR не нужен.
- Визуальная проверка приложения не выполнялась и не требуется для этого Markdown-only diff; UI, SVG-схемы и APK не изменялись. Экран устройства/runtime и выпуск APK не проверялись.
- После финального staging `git diff --cached --check` успешно проверяет весь четырёхфайловый diff; `git diff --check` не находит дополнительных unstaged изменений.

### CI / блокеры

- Исторический PR #32 имеет успешные `build` и `validate`; эти результаты не относятся к текущему изменению.
- Локальные Android Gradle-тесты и сборки не запускались: Android-код не менялся, а `java`, `JAVA_HOME`, `ANDROID_HOME` и `ANDROID_SDK_ROOT` в этом окружении недоступны/не заданы. APK не выпускался. CI документационного PR нужно проверить на актуальном head.
- PR для этого независимого методического изменения ещё должен быть создан из текущей ветки после фиксации diff. Не объявляй работу завершённой и не указывай merge SHA до фактического merge. Слияние — только через обычный GitHub merge при успешных обязательных проверках; недоступность branch-protection API (`403`) не является разрешением обходить правила.

---

Исторические отчёты PR #31/#32 и пользовательского руководства не переписывались. Дата `2026-11-26` относится только к этой текущей методической ревизии.