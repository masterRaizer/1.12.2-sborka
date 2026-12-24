package packfixes;

import com.feed_the_beast.ftbquests.quest.Chapter;
import com.feed_the_beast.ftbquests.quest.Quest;
import com.feed_the_beast.ftbquests.quest.QuestData;
import com.feed_the_beast.ftbquests.quest.ServerQuestFile;
import com.feed_the_beast.ftbquests.quest.task.ItemTask;
import com.feed_the_beast.ftbquests.quest.task.Task;
import com.feed_the_beast.ftbquests.quest.task.TaskData;
import com.feed_the_beast.ftbquests.util.FTBQuestsInventoryListener;
import com.latmod.mods.itemfilters.api.ItemFiltersAPI;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * FTB Quests goes through all quests and all their tasks on every inventory change. An item task can only advance when
 * the inventory holds one of its items, so look the tasks up by the items held. Order, conditions and the submission
 * itself are those of FTBQuestsInventoryListener.detect; tasks with item filters are always tried.
 */
public final class QuestIndex {
    public static volatile boolean enabled = true;
    /** Rebuilt at least this often, in case something changes a task without telling. */
    private static final long MAX_AGE = 60_000_000_000L;

    private static ServerQuestFile file;
    private static volatile boolean changed = true;
    private static long built;
    /** All tasks that take items from the inventory, in the order of the quest file. */
    private static final List<Task> TASKS = new ArrayList<>();
    private static final Map<Item, BitSet> BY_ITEM = new IdentityHashMap<>();
    private static final BitSet ALWAYS = new BitSet();

    public static void questsChanged() {
        changed = true;
    }

    /** Tasks that could advance with this inventory. */
    public static List<Task> candidates(EntityPlayerMP player, ItemStack crafted) {
        ServerQuestFile current = ServerQuestFile.INSTANCE;
        if (changed || file != current || System.nanoTime() - built > MAX_AGE) {
            build(current);
        }
        BitSet found = (BitSet) ALWAYS.clone();
        add(found, crafted);
        for (ItemStack stack : player.inventory.mainInventory) {
            add(found, stack);
        }
        List<Task> tasks = new ArrayList<>(found.cardinality());
        for (int i = found.nextSetBit(0); i >= 0; i = found.nextSetBit(i + 1)) {
            tasks.add(TASKS.get(i));
        }
        return tasks;
    }

    public static void detect(EntityPlayerMP player, ItemStack crafted, int excluded) {
        PerfFixes.working("questIndex");
        QuestData data = ServerQuestFile.INSTANCE.getData(player);
        if (data == null) {
            return;
        }
        Quest quest = null;
        boolean open = false;
        for (Task task : candidates(player, crafted)) {
            TaskData<?> progress = data.getTaskData(task);
            if (task.quest != quest) {
                quest = task.quest;
                open = quest.canStartTasks(data);
            }
            if (open && task.id != excluded && task.submitItemsOnInventoryChange()) {
                progress.submitTask(player, crafted);
            }
        }
    }

    /** The check that DigWatch put off: what the inventory listener would have done. */
    static void check(EntityPlayerMP player) {
        if (ServerQuestFile.INSTANCE != null) {
            FTBQuestsInventoryListener.detect(player, ItemStack.EMPTY, 0);
        }
    }

    private static void add(BitSet found, ItemStack stack) {
        if (!stack.isEmpty()) {
            BitSet tasks = BY_ITEM.get(stack.getItem());
            if (tasks != null) {
                found.or(tasks);
            }
        }
    }

    private static void build(ServerQuestFile current) {
        changed = false;
        file = current;
        built = System.nanoTime();
        TASKS.clear();
        BY_ITEM.clear();
        ALWAYS.clear();
        for (Chapter chapter : current.chapters) {
            for (Quest quest : chapter.quests) {
                for (Task task : quest.tasks) {
                    if (!task.submitItemsOnInventoryChange()) {
                        continue;
                    }
                    int index = TASKS.size();
                    TASKS.add(task);
                    if (task.getClass() != ItemTask.class) {
                        ALWAYS.set(index);
                        continue;
                    }
                    for (ItemStack wanted : ((ItemTask) task).items) {
                        if (ItemFiltersAPI.isFilter(wanted)) {
                            ALWAYS.set(index);
                        } else {
                            BY_ITEM.computeIfAbsent(wanted.getItem(), ignored -> new BitSet()).set(index);
                        }
                    }
                }
            }
        }
    }

    private QuestIndex() {}
}
