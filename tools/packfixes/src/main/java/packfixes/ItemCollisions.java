package packfixes;

import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.util.ClassInheritanceMultiMap;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import java.util.ArrayList;
import java.util.List;

/**
 * A moving item asks for all entities around it that it could collide with, twice per tick. Dropped items and
 * experience orbs never stop anything, but vanilla walks through all of them, so N items in one place cost N * N
 * checks. Every chunk section keeps a second list without them, and moving items look only at that one.
 */
public final class ItemCollisions {
    public static volatile boolean enabled = true;

    /** Implemented by ClassInheritanceMultiMap. */
    public interface Section {
        List<Object> packfixes$obstacles();
    }

    /** Known classes only: a subclass from another mod may have a collision box. Clumps merges orbs into its own. */
    public static boolean passable(Object entity) {
        return entity != null && (entity.getClass() == EntityItem.class || entity.getClass() == EntityXPOrb.class
                || entity instanceof EntityXPOrb
                && entity.getClass().getName().equals("com.blamejared.clumps.entities.EntityXPOrbBig"));
    }

    /** World.getEntitiesWithinAABBExcludingEntity without items and experience orbs. */
    public static List<Entity> obstacles(World world, Entity mover, AxisAlignedBB box) {
        PerfFixes.working("itemCollisions");
        List<Entity> found = new ArrayList<>();
        double r = World.MAX_ENTITY_RADIUS;
        int x1 = MathHelper.floor((box.maxX + r) / 16), z1 = MathHelper.floor((box.maxZ + r) / 16);
        int y0 = MathHelper.floor((box.minY - r) / 16), y1 = MathHelper.floor((box.maxY + r) / 16);
        for (int x = MathHelper.floor((box.minX - r) / 16); x <= x1; x++) {
            for (int z = MathHelper.floor((box.minZ - r) / 16); z <= z1; z++) {
                Chunk chunk = world.getChunkProvider().getLoadedChunk(x, z);
                if (chunk == null) continue;
                ClassInheritanceMultiMap<Entity>[] sections = chunk.getEntityLists();
                int last = MathHelper.clamp(y1, 0, sections.length - 1);
                for (int y = MathHelper.clamp(y0, 0, sections.length - 1); y <= last; y++) {
                    if (sections[y].isEmpty()) continue;
                    for (Object o : ((Section) sections[y]).packfixes$obstacles()) {
                        Entity e = (Entity) o;
                        if (e == mover || !e.getEntityBoundingBox().intersects(box)) continue;
                        found.add(e);
                        Entity[] parts = e.getParts();
                        if (parts == null) continue;
                        for (Entity part : parts) {
                            if (part != mover && part.getEntityBoundingBox().intersects(box)) found.add(part);
                        }
                    }
                }
            }
        }
        return found;
    }

    private ItemCollisions() {}
}
