package chestplus.client;

import chestplus.ChestPlus;
import chestplus.CommonProxy;
import chestplus.MsgCells;
import chestplus.TileBigChest;
import chestplus.Tier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.item.Item;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public class ClientProxy extends CommonProxy {
    @Override
    public void preInit() {
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(new ClientEvents());
        ClientRegistry.bindTileEntitySpecialRenderer(TileBigChest.class, new BigChestRenderer());
    }

    @SubscribeEvent
    public void models(ModelRegistryEvent e) {
        for (Tier tier : Tier.VALUES) {
            ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(ChestPlus.BLOCK), tier.ordinal(),
                new ModelResourceLocation(ChestPlus.BLOCK.getRegistryName(), "tier=" + tier.name));
        }
    }

    @Override
    public Object gui(EntityPlayer player, TileBigChest chest) {
        return new GuiBigChest(player.inventory, chest);
    }

    @Override
    public void cells(MsgCells msg) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> {
            Container open = mc.player == null ? null : mc.player.openContainer;
            if (open == null || open.windowId != msg.window) {
                return;
            }
            for (int i = 0; i < msg.slots.length; i++) {
                if (msg.slots[i] < open.inventorySlots.size()) {
                    open.putStackInSlot(msg.slots[i], msg.stacks[i]);
                }
            }
            if (mc.currentScreen instanceof GuiBigChest) {
                ((GuiBigChest) mc.currentScreen).contentsChanged();
            }
        });
    }
}
