package chestplus;

import net.minecraft.entity.player.EntityPlayer;

public class CommonProxy {
    public void preInit() {}

    public Object gui(EntityPlayer player, TileBigChest chest) {
        return null;
    }

    public void cells(MsgCells msg) {}
}
