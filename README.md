# Сборка 1.12.2 (оптимизированная)

Самодельная сборка Minecraft **1.12.2** на **Forge 14.23.5.2860** для Prism Launcher. 216 jar-файлов модов (и ещё 1 в `mods/1.12.2/`, полный список в [`MODS.md`](MODS.md)): техника (IC2, Mekanism, Thermal, Ender IO, AE2, Draconic), Tinkers, Biomes O' Plenty, Quark, Mowzie's Mobs, Atum и др., плюс свои моды (modernbackports, PackQuests с книгой квестов FTB Quests, packfixes, guidetech и др.).

## Что в репозитории

| Путь | Что |
|---|---|
| [`MODS.md`](MODS.md) | полный список модов с SHA-1 и ссылками |
| `minecraft/config/` | все конфиги модов |
| `minecraft/options*.txt` | настройки игры и OptiFine |
| `instance/` | `instance.cfg` (память, JVM-аргументы) и `mmc-pack.json` (версии MC и Forge) для Prism |
| `tools/` | `gen_prompts.py` собирает готовые промпты и «ПОРЯДОК ЗАПУСКА.txt» из `docs/backport-prompts.md`; Python-скрипты: патчи Enchanting Plus и Tinkers' Addons, правки производительности, включение спавна в мирах |
| [`docs/assistant-handoff.md`](docs/assistant-handoff.md) | **текущее состояние сборки, правила тестов и открытые задачи** (читать первым) |
| [`docs/CONTEXT.md`](docs/CONTEXT.md) | сводка ранней оптимизации (до 23.11.2026), дальше смотрите handoff |
| [`docs/structure-mods.md`](docs/structure-mods.md) | какие постройки спавнят толпы мобов и как это настроить |
| [`docs/session-log.md`](docs/session-log.md) | полный лог переписки по оптимизации |
| [`docs/backport-prompts.md`](docs/backport-prompts.md) | промпты для агента Claude: слияние бэкпортов в один мод, контент 1.13–1.21, проигравшие на голосованиях мобы и данжи |
| [`docs/dimensions.md`](docs/dimensions.md) | какие измерения добавить, включая порты с новых версий |
| [`docs/manual-checklist.md`](docs/manual-checklist.md) | ручная проверка в игре после каждого этапа агента |

**Jar-файлов модов здесь нет.** Многие моды (например, OptiFine) запрещают перезалив, поэтому качайте их по [`MODS.md`](MODS.md).

## Как собрать инстанс

1. В Prism создайте инстанс Minecraft 1.12.2 + Forge 14.23.5.2860 (или скопируйте `instance/mmc-pack.json`).
2. Скачайте моды из `MODS.md` в `minecraft/mods/`.
3. Скопируйте `minecraft/config/` и `minecraft/options*.txt` поверх. Книги квестов FTB Quests (`config/ftbquests/normal`) в репозитории нет: её генерирует мод PackQuests (`packquests/_generated/ftbgenNN`).
4. Java 8, JVM-аргументы из `instance/instance.cfg`. Память: в `instance.cfg` записано 6144/6144 МБ, но с 04.12.2026 на ноутбуке владельца стоит Min 4096 / Max 10240 МБ (см. `docs/assistant-handoff.md`).
5. На ноутбуке с двумя видеокартами переключите `javaw.exe` на дискретную: Windows → Дисплей → Графика.
