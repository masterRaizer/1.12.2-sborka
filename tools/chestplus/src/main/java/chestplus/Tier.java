package chestplus;

import net.minecraft.util.IStringSerializable;

public enum Tier implements IStringSerializable {
    NETHERITE("netherite", 168, 18, 0xFF6B5560),
    DRACONIUM("draconium", 216, 21, 0xFF8A4FC0),
    AWAKENED("awakened", 324, 24, 0xFFE07A1E),
    CHAOTIC("chaotic", 504, 27, 0xFFB01E1E);

    public static final Tier[] VALUES = values();
    public final String name;
    public final int cells, upgrades, color;

    Tier(String name, int cells, int upgrades, int color) {
        this.name = name;
        this.cells = cells;
        this.upgrades = upgrades;
        this.color = color;
    }

    @Override
    public String getName() {
        return this.name;
    }

    public static Tier of(int meta) {
        return VALUES[meta >= 0 && meta < VALUES.length ? meta : 0];
    }
}
