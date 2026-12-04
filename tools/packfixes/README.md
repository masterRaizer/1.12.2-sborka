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
- `ic2WorkbenchNoClientRecipeSearch` (клиент, с 0.3.0): промышленный верстак IC2 (`ic2:te` 88) на клиенте перебирал все
  рецепты сборки на каждую ячейку, которую сервер присылает при открытии (~14 раз по сетке 3×3 и ~160 раз по боковым
  сеткам молота/кусачек, 0,25–0,4 с подвисания на открытие, замер 04.12.2026). Поздние миксины (MixinBooter,
  `remap = false`, SRG `func_75130_a` и `InvSlotCraftingCombo.getOutputStack`) пропускают поиск на клиенте; результат
  приходит с сервера, как у ванильного верстака. Сервер не меняется. `debug/ic2WorkbenchTiming` пишет в лог каждый поиск
  и его время. Для процессора миксинов IC2 jar подключён `compileOnly` из инстанса 1.12.2-edit (`gradle/scripts/dependencies.gradle`).
  Автотест: `packautotest/scenarios/ic2-workbench-freeze.json` (постоянный сервер, верстак в небе над игроком, всё убирает).
