package backpackplus;

import net.minecraftforge.common.config.Config;

@Config(modid = BackpackPlus.ID, name = BackpackPlus.ID)
public final class Cfg {
    private Cfg() {}

    @Config.RequiresMcRestart
    @Config.RangeInt(min = 121, max = 1024)
    @Config.Comment("Слоты хранения дракониевого рюкзака")
    public static int draconicSlots = 168;
    @Config.RequiresMcRestart
    @Config.RangeInt(min = 121, max = 1024)
    @Config.Comment("Слоты хранения пробуждённого рюкзака")
    public static int awakenedSlots = 216;
    @Config.RequiresMcRestart
    @Config.RangeInt(min = 121, max = 1024)
    @Config.Comment("Слоты хранения хаотического рюкзака")
    public static int chaoticSlots = 288;

    @Config.RequiresMcRestart
    @Config.Comment({"Места под улучшения по размеру хранилища: 'слотов=мест'.",
        "Берётся первая строка, в которую помещается размер рюкзака. На клиенте и сервере должно совпадать."})
    public static String[] upgradePlaces = {"27=14", "54=15", "81=16", "108=18", "120=20", "168=22", "216=24", "288=25"};

    @Config.RangeInt(min = 64, max = 1000000)
    @Config.Comment("Сколько предметов помещается в один слот сетки «Большого верстака»")
    public static int bigCraftingLimit = 10000;

    @Config.Comment("Дроп срубленных деревьев сразу в рюкзак, если в улучшении подбора включён «Сбор»")
    public static boolean treeDrops = true;
}
