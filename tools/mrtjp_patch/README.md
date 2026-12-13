# Патч MrTJPCore 1.12.2-2.1.4.43: каскадная генерация (мраморные пещеры и вулканы ProjectRed)

Руды ProjectRed выключены в `ProjectRed.cfg` (их ставит CoFH World), каскад MrTJPCore дают только
`Marble Caves` и `Volcanos` (оба через `mrtjp/core/world/GenLogicUniform`).

Что меняет:
- `GenLogicUniform$$anonfun$generate_impl$1`: старт `chunkX*16 + nextInt(16)` получает ванильный сдвиг +8 по X/Z.
- Во всех `mrtjp/core/world/WorldGen*` и `TWorldGenerator*` вызовы World (getBlockState, isAirBlock, setBlockState,
  setBlockToAir, canSeeSky, notifyNeighborsOfStateChange, neighborChanged, immediateBlockTick), CCL
  `BlockUtils.fireBlockUpdate` и `WorldLib.isBlockTouchingAir` идут через новый класс `mrtjp/core/world/NoCascade`:
  блоки в незагруженных чанках не читаются (читаются как бедрок) и не пишутся. Блок на краю загруженной области
  ставится с флагами 2|16 (без обновления соседей и наблюдателей): иначе `markAndNotifyBlock` читает соседа и
  грузит чанк (это была главная причина каскада, видно по стеку). Пещера 4096 блоков или вулкан
  обрезаются по краю загруженной области вместо загрузки соседнего чанка.
- Патчер сверяет число заменённых вызовов (сейчас 18) и падает, если сборка MrTJPCore другая.

Сборка (JDK 8 или новее с `--release 8`; ASM `asm-debug-all-5.2` из libraries Forge-сервера):

    javac --release 8 -d stubs-out $(find stubs -name '*.java')
    javac --release 8 -cp stubs-out -d guard src/mrtjp/core/world/NoCascade.java
    javac --release 8 -cp asm-debug-all-5.2.jar -d tool PatchMrtjp.java
    java -cp "asm-debug-all-5.2.jar;tool" PatchMrtjp MrTJPCore-1.12.2-2.1.4.43-universal.jar guard/mrtjp/core/world/NoCascade.class MrTJPCore-1.12.2-2.1.4.43-nocascade.jar

`stubs/` только для компиляции (SRG-имена). NoCascade.class из заглушек побайтно совпадает со сборкой
против настоящих классов Minecraft 1.12.2 (SRG) и CodeChickenLib 3.2.3.358.

Проверено 13.12.2026 в облаке (Forge 14.23.5.2860 + CCL, ForgeMultipart, ProjectRed Base/World, MrTJPCore,
`ProjectRed.cfg` сборки; jar сервера и библиотеки с `C:\minecraft-server\servers\sborka`):

| Сид, чанков | Оригинал | С патчем |
|---|---|---|
| 2026121301, 1500 | 56 строк `MrTJPCore loaded a new chunk` | 0 |
| 777123, 3000 | 24 | 0 |

TPS 20, исключений 0. Мрамор и базальт ProjectRed генерируются (сид 2026121301: 88 580 блоков
`projectred-exploration:stone` с патчем, 67 182 без; места другие из-за сдвига +8). Со всей сборкой не проверено.

Оригинал SHA-1 `981382e6…`; на полной сборке ставить вместо него, оригинал в `removed_mods`.
