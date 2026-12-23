package chestplus;

/** Slots: chest cells, 36 player slots, upgrade places. */
public interface IBigContainer {
    /** null for a chest that takes no upgrades */
    BigLogic cpLogic();

    /** Upgrade places per column next to the old chests. Lower down are the buttons of Quark. */
    int OLD_ROWS = 6;
}
