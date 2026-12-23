# packfixes

Мелкие исправления сборки (клиент и сервер, каждое выключается в `config/packfixes.cfg`).
Сборка: скопировать шаблон dynlight (build.gradle, gradle/, gradlew, settings.gradle) в `F:\minecraft-mods\packfixes`,
`./gradlew --no-daemon build` на JDK 25 из `.gradle/jdks`.

- `dynamicTreesThickRings` (клиент): с VintageFix `dynamic_resources` модели грузятся после сшивки атласа, и Dynamic Trees
  не успевает зарегистрировать текстуры колец толстых стволов — низ/верх ствола 3×3 фиолетово-чёрный. Мод регистрирует
  кольца всех `BlockBranchThick` в `TextureStitchEvent.Pre` (HIGH).
- `vanillaAxesFullSpeed` (клиент и сервер, должно совпадать): TreeChopper делит скорость рубки на половину числа брёвен,
  и деревянный/каменный/железный топор на большом дереве медленнее руки. Мод (BreakSpeed, LOWEST) возвращает этим трём
  топорам обычную скорость по дереву; дерево по-прежнему валится целиком.
- `tinkersAxesFullSpeed` (клиент и сервер, должно совпадать, с 0.6.0): то же замедление TreeChopper для топоров Tinkers
  (топорик, топор лесоруба, мотыга-топор). Ветки Dynamic Trees для TreeChopper тоже «брёвна», поэтому падающие деревья
  замедлялись дважды: толщиной ствола и числом веток. Поздний миксин (`mixins.packfixes.treechopper.json`) пропускает
  `CommonProxy.BreakingBlock` для предметов `tconstruct`: скорость как у присевшего игрока, с бонусами свойств
  инструмента; дерево валится целиком. Проверка: `cloudcheck/TreeCheck.java`.
- `dynamicTreesFellThemselves` (клиент и сервер, должно совпадать, с 0.7.0): TreeChopper не трогает ветки Dynamic Trees.
  Раньше при рубке стоя он ломал их сам, Dynamic Trees уходил в `sloppyBreak` с пустым дропом, и дерево не давало брёвен.
  Теперь дерево всегда валит Dynamic Trees (`BlockBranch.futureBreak`), для любых топоров.
- `tree_luck/tinkersLuckMoreLogs`, `percentPerLevel` (25), `maxLevel` (20) (сервер, с 0.7.0): «Удача» (лазурит) на
  топорах Tinkers даёт +25% брёвен за уровень. Обычные деревья: прибавка выпадает внутри `TreeHandler.DestroyTree` и в
  `HarvestDropsEvent`, только если у брёвен есть живая листва (не поставленная игроком), иначе брёвна можно было бы
  размножать. У Dynamic Trees такое правило своё, миксин добавляет к нему процент и предел из настроек. Проверка:
  `cloudcheck/LuckCheck.java` (с `-Dtreecheck.off=true` при выключенных опциях).
- `tinkersReforgedBlockModels` (клиент, с 0.8.0): блоки ковара, лавиума и кивиума Tinkers' Reforged были фиолетово-чёрными:
  в их blockstate написано `default`/`variant` вместо `defaults`/`variants`. Заменить файл своим нельзя: игра читает
  blockstate из всех наборов ресурсов сразу, и битый файл всё равно роняет разбор. Поэтому `ReforgedBlocksFix`
  переводит блоки и предметы на исправленные файлы `assets/packfixes/blockstates`, текстуры берутся из самого мода.
- Ресурсы поверх чужих модов (клиент, с 0.8.0, `src/main/resources/assets`, поэтому у `@Mod` есть `after:` на эти моды):
  варианты 29 расплавов в `tconstruct:fluid_block` (Moar Tinkers, Draconic Armory Casting, жидкий аметист Tinkers'
  Backports): вылитый в мир расплав был фиолетовым; саженцы высокой берёзы и цветущей яблони Dynamic Trees (рисовались
  каменными); предмет «Эктоплазма» Extra Bees; контроллер ядра сингулярности NovaEngineering (вид как у контроллера
  геоцентрического бура, своего вида у мода нет); внутренние грани верха улучшенных дробителя и проводного зарядника Ender IO.
- `ic2WorkbenchNoClientRecipeSearch` (клиент, с 0.3.0): промышленный верстак IC2 (`ic2:te` 88) на клиенте перебирал все
  рецепты сборки на каждую ячейку, которую сервер присылает при открытии (~14 раз по сетке 3×3 и ~160 раз по боковым
  сеткам молота/кусачек, 0,25–0,4 с подвисания на открытие, замер 04.12.2026). Поздние миксины (MixinBooter,
  `remap = false`, SRG `func_75130_a` и `InvSlotCraftingCombo.getOutputStack`) пропускают поиск на клиенте; результат
  приходит с сервера, как у ванильного верстака. Сервер не меняется. `debug/ic2WorkbenchTiming` пишет в лог каждый поиск
  и его время. Для процессора миксинов IC2 jar подключён `compileOnly` из инстанса 1.12.2-edit (`gradle/scripts/dependencies.gradle`).
  Автотест: `packautotest/scenarios/ic2-workbench-freeze.json` (постоянный сервер, верстак в небе над игроком, всё убирает).
- `backpackEverlastingFood` (клиент и сервер, с 0.5.0): «Улучшение кормления» и «Продвинутое улучшение кормления»
  Retro Sophisticated Backpacks пускали в слот фильтра и в кормёжку только `ItemFood`, а бесконечная еда Artifacts
  (`artifacts:everlasting_*`, 18 предметов) — обычный `Item`, поэтому в фильтр не вставлялась и не елась. Поздние миксины
  (`mixins.packfixes.backpack.json`, `remap = false`, только если стоит `retro_sophisticated_backpacks`): `@Redirect` на
  `instanceof ItemFood` в `isItemValid` слотов фильтра (обе обёртки и `FoodFilterSlotSH` интерфейса), в `checkFilter` и в
  `BackpackDataFixer.fixFeedingUpgrade` (иначе после перезахода фильтр чистится); `getFoodSlot` сначала ищет бесконечную
  еду, прошедшую фильтр, с тем же правилом, что мод применяет к обычной еде (FULL/HALF/ALWAYS, «есть при ранении»).
  Еда не тратится: `onItemUseFinish` возвращает тот же стек. Какие предметы есть, решает фильтр игрока.
  Для процессора миксинов RSB и ModularUI jar подключены `compileOnly` из инстанса 1.12.2-edit; у миксина с несколькими целями суперкласс должен совпадать с их общим предком (иначе процессор миксинов падает), поэтому слот интерфейса — отдельный миксин.
  Проверка: `cloudcheck/PfCheck.java` (тестовый мод на SRG-именах для облачного тулчейна, 18 проверок: фильтр, кормёжка,
  приоритет, сохранение, «при ранении», регресс и выключенная опция; прогон 19.12.2026: pass=18 fail=0).
