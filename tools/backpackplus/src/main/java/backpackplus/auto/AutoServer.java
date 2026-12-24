package backpackplus.auto;

import backpackplus.BackpackPlus;
import backpackplus.Bags;
import backpackplus.BigCrafting;
import com.cleanroommc.retrosophisticatedbackpacks.capability.BackpackWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.capability.upgrade.UpgradeWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.common.gui.slot.ModularUpgradeSlot;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Orders of the players. The recipe book is read in small portions, plans are made in a separate thread, and only the
 * finished plan is carried out on the server thread.
 */
public final class AutoServer {
    private static final long BOOK_NANOS = 5_000_000, PLAN_NANOS = 2_000_000_000L;
    private static final int CHECK_TICKS = 20, MAX_TRIES = 12;

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static final ConcurrentLinkedQueue<Runnable> FINISHED = new ConcurrentLinkedQueue<>();
    /** Kept apart from the sessions: a respawned player is a new one, but the client tells every recipe only once. */
    private static final Map<UUID, Machines> MACHINES = new HashMap<>();
    private static ExecutorService worker;
    private static Book book;
    private static int bookSource;
    private static boolean bookWanted;
    private static int ticks;

    /** What has to be planned now. */
    private static final class Order {
        BackpackWrapper bag;
        AutoCraftWrapper upgrade;
        int slot;
        ItemStack target;
        int count, choice;
        boolean goal;

        boolean same(Order o) {
            return o != null && o.bag == this.bag && o.slot == this.slot && o.count == this.count && o.choice == this.choice && o.goal == this.goal
                && Net.same(o.target, this.target);
        }
    }

    private static final class Session {
        final EntityPlayerMP player;
        /** Chosen in the open window, not the goal. */
        ItemStack target = ItemStack.EMPTY;
        int slot = -1, count = 1, choice = -1;
        boolean craft, running, dirty, shown;
        int tries, result;
        Order last;
        long hash;

        Session(EntityPlayerMP player) {
            this.player = player;
        }
    }

    /** The upgrade in an open window. */
    private static ModularUpgradeSlot slot(EntityPlayerMP player, int index) {
        if (index >= 0 && player.openContainer instanceof BigCrafting.ContainerAccess) {
            for (Slot slot : player.openContainer.inventorySlots) {
                if (slot instanceof ModularUpgradeSlot && slot.getSlotIndex() == index) {
                    return wrapper(slot.getStack()) == null ? null : (ModularUpgradeSlot) slot;
                }
            }
        }
        return null;
    }

    private static AutoCraftWrapper wrapper(ItemStack stack) {
        UpgradeWrapper<?> upgrade = Bags.upgrade(stack);
        return upgrade instanceof AutoCraftWrapper ? (AutoCraftWrapper) upgrade : null;
    }

    static void ask(EntityPlayerMP player, Net.Ask ask) {
        ModularUpgradeSlot slot = slot(player, ask.slot);
        if (slot == null) {
            return;
        }
        AutoCraftWrapper upgrade = wrapper(slot.getStack());
        Session s = SESSIONS.computeIfAbsent(player.getUniqueID(), id -> new Session(player));
        bookWanted = true;
        s.slot = ask.slot;
        s.dirty = true;
        s.result = Net.NO_RESULT;
        s.craft = false;
        int count = Math.max(1, Math.min(Net.MAX_COUNT, ask.count));
        int choice = Math.max(-1, ask.choice);
        switch (ask.action) {
            case Net.VIEW:
            case Net.CRAFT:
                s.target = ask.target;
                s.count = count;
                s.choice = choice;
                s.craft = ask.action == Net.CRAFT && !ask.target.isEmpty();
                s.tries = 0;
                break;
            case Net.GOAL:
                upgrade.goal = ask.target;
                upgrade.count = count;
                upgrade.choice = choice;
                s.target = ItemStack.EMPTY;
                slot.packPatchDirty();
                break;
            case Net.CLEAR:
                upgrade.goal = ItemStack.EMPTY;
                slot.packPatchDirty();
                break;
            case Net.HUD:
                upgrade.hud = !upgrade.hud;
                slot.packPatchDirty();
                break;
            default:
        }
    }

    static void hints(EntityPlayerMP player, List<Net.Hint> hints) {
        if (MACHINES.computeIfAbsent(player.getUniqueID(), id -> new Machines()).add(hints)) {
            Session s = SESSIONS.get(player.getUniqueID());
            if (s != null) {
                s.dirty = true;
            }
        }
    }

    private static Order order(Session s) {
        ModularUpgradeSlot slot = slot(s.player, s.slot);
        if (slot == null) {
            s.slot = -1;
            s.craft = false;
            s.target = ItemStack.EMPTY;
        } else {
            Order o = new Order();
            o.bag = ((BigCrafting.ContainerAccess) s.player.openContainer).bp$bag();
            o.upgrade = wrapper(slot.getStack());
            o.slot = s.slot;
            if (!s.target.isEmpty()) {
                o.target = s.target;
                o.count = s.count;
                o.choice = s.choice;
                o.goal = Net.same(s.target, o.upgrade.goal) && s.count == o.upgrade.count && s.choice == o.upgrade.choice;
                return o;
            }
            return goal(o);
        }
        for (BackpackWrapper bag : Bags.of(s.player)) {
            for (ItemStack stack : bag.getUpgradeItemStackHandler().getInventory()) {
                AutoCraftWrapper upgrade = wrapper(stack);
                if (upgrade != null) {
                    bookWanted = true;
                    if (upgrade.hud && !upgrade.goal.isEmpty()) {
                        Order o = new Order();
                        o.bag = bag;
                        o.upgrade = upgrade;
                        o.slot = -1;
                        return goal(o);
                    }
                }
            }
        }
        return null;
    }

    private static Order goal(Order o) {
        o.target = o.upgrade.goal;
        o.count = o.upgrade.count;
        o.choice = o.upgrade.choice;
        o.goal = !o.target.isEmpty();
        return o;
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        for (Runnable done; (done = FINISHED.poll()) != null; ) {
            done.run();
        }
        ticks++;
        if (bookWanted && (book == null || !book.ready)) {
            if (book == null) {
                book = new Book();
                bookSource = source();
            }
            if (!book.read && book.build(System.nanoTime() + BOOK_NANOS)) {
                worker().execute(book::arrange);
            }
        }
        boolean check = ticks % CHECK_TICKS == 0;
        if (check && ticks % (CHECK_TICKS * 30) == 0 && book != null && book.ready && source() != bookSource) {
            // scripts were reloaded
            book = null;
        }
        if (check) {
            for (EntityPlayerMP player : FMLCommonHandler.instance().getMinecraftServerInstance().getPlayerList().getPlayers()) {
                Session s = SESSIONS.get(player.getUniqueID());
                if (s == null || s.player != player) {
                    SESSIONS.put(player.getUniqueID(), new Session(player));
                }
            }
        }
        for (Session s : SESSIONS.values()) {
            if (!s.running && (check || s.dirty)) {
                try {
                    refresh(s);
                } catch (RuntimeException e) {
                    BackpackPlus.LOG.error("Autocrafter order failed", e);
                    fail(s);
                }
            }
        }
    }

    private static int source() {
        return CraftingManager.REGISTRY.getKeys().size() * 31 + FurnaceRecipes.instance().getSmeltingList().size();
    }

    private static void refresh(Session s) {
        Order o = order(s);
        if (o == null || o.target.isEmpty()) {
            if (s.shown || s.dirty) {
                Net.Reply reply = new Net.Reply();
                reply.slot = o == null ? -1 : o.slot;
                reply.hud = o != null && o.upgrade.hud;
                reply.result = s.result;
                Net.send(s.player, reply);
            }
            s.shown = false;
            s.dirty = false;
            s.last = null;
            return;
        }
        if (book == null || !book.ready) {
            Net.Reply reply = head(s, o);
            reply.state = Net.READING;
            reply.percent = book == null ? 0 : book.percent();
            Net.send(s.player, reply);
            s.shown = true;
            s.dirty = false;
            s.last = null;
            return;
        }
        long hash = Stock.hash(o.bag);
        if (!s.dirty && !s.craft && hash == s.hash && o.same(s.last)) {
            return;
        }
        s.dirty = false;
        s.last = o;
        s.hash = hash;
        Book now = book;
        // may teach the book new items, so it goes before the stock
        Ways ways = MACHINES.computeIfAbsent(s.player.getUniqueID(), id -> new Machines()).ways(now);
        Stock stock = new Stock(now, o.bag);
        int target = now.find(o.target);
        if (target < 0) {
            fail(s);
            return;
        }
        s.running = true;
        worker().execute(() -> {
            Plan plan = null;
            try {
                plan = new Planner(now, ways, stock, System.nanoTime() + PLAN_NANOS).plan(target, o.count, o.choice);
            } catch (Throwable e) {
                BackpackPlus.LOG.error("Autocrafter could not plan {}", o.target, e);
            }
            Plan made = plan;
            FINISHED.add(() -> finished(s, o, now, made));
        });
    }

    private static ExecutorService worker() {
        if (worker == null) {
            worker = Executors.newSingleThreadExecutor(task -> {
                Thread thread = new Thread(task, "Backpack autocrafter");
                thread.setDaemon(true);
                thread.setPriority(Thread.NORM_PRIORITY - 1);
                return thread;
            });
        }
        return worker;
    }

    private static void fail(Session s) {
        Order o = order(s);
        s.craft = false;
        s.dirty = false;
        s.last = o;
        if (o != null && !o.target.isEmpty()) {
            Net.Reply reply = head(s, o);
            reply.state = Net.FAILED;
            Net.send(s.player, reply);
            s.shown = true;
        }
    }

    private static void finished(Session s, Order o, Book used, Plan plan) {
        s.running = false;
        if (SESSIONS.get(s.player.getUniqueID()) != s) {
            return;
        }
        if (plan == null) {
            fail(s);
            return;
        }
        Order now = order(s);
        if (now == null || !o.same(now)) {
            s.dirty = true;
            return;
        }
        if (s.craft && plan.enough()) {
            Crafter.Result result = Crafter.run(used, s.player, o.bag, plan);
            if ((result == Crafter.Result.CHANGED || result == Crafter.Result.WRONG_RECIPE) && ++s.tries < MAX_TRIES) {
                s.dirty = true;
                return;
            }
            s.craft = false;
            s.result = result == Crafter.Result.DONE ? Net.DONE : result == Crafter.Result.NO_ROOM ? Net.NO_ROOM
                : result == Crafter.Result.TOO_BIG ? Net.TOO_BIG : Net.CHANGED;
            if (result == Crafter.Result.DONE) {
                if (o.goal) {
                    o.upgrade.goal = ItemStack.EMPTY;
                    ModularUpgradeSlot slot = slot(s.player, s.slot);
                    if (slot != null) {
                        slot.packPatchDirty();
                    }
                }
                // the window shows whether one more order is possible
                s.dirty = true;
                return;
            }
        }
        s.craft = false;
        if (s.dirty) {
            // something new is known already, the next plan follows at once
            return;
        }
        Net.Reply reply = head(s, o);
        reply.state = Net.PLAN;
        fill(reply, used, plan);
        Net.send(s.player, reply);
        s.shown = true;
    }

    private static Net.Reply head(Session s, Order o) {
        Net.Reply reply = new Net.Reply();
        reply.slot = o.slot;
        reply.goal = o.goal;
        reply.hud = o.upgrade.hud;
        reply.target = o.target;
        reply.count = o.count;
        reply.result = s.result;
        return reply;
    }

    private static void fill(Net.Reply reply, Book book, Plan plan) {
        reply.enough = plan.enough();
        reply.rough = plan.rough;
        reply.recipes = plan.choices;
        reply.recipe = plan.choice < 0 ? -1 - plan.choice : plan.choice;
        if (plan.recipe != null) {
            for (int i = 0; i < plan.recipe.parts.length; i++) {
                int id = book.ingredients.get(plan.recipe.parts[i])[0];
                for (Plan.Step step : plan.steps) {
                    if (step.recipe == plan.recipe && !step.taken[i].ids.isEmpty()) {
                        id = step.taken[i].ids.getInt(0);
                    }
                }
                reply.parts.add(new Net.Line(book.protos[id], plan.recipe.amounts[i], 0, Net.TABLE));
            }
        }
        plan.missing.int2LongEntrySet().forEach(e -> reply.missing.add(new Net.Line(book.protos[e.getIntKey()], e.getLongValue(), plan.have.get(e.getIntKey()), Net.TABLE)));
        plan.fuel.int2LongEntrySet().forEach(e -> reply.fuel.add(new Net.Line(book.protos[e.getIntKey()], e.getLongValue(), 0, Net.TABLE)));
        Map<Long, Long> made = new java.util.LinkedHashMap<>();
        for (Plan.Step step : plan.steps) {
            made.merge(step.recipe.out * 3L + (step.recipe.machine ? Net.MACHINE : step.recipe.recipe == null ? Net.FURNACE : Net.TABLE), step.crafts * step.recipe.outCount, Long::sum);
        }
        made.forEach((key, count) -> reply.steps.add(new Net.Line(book.protos[(int) (key / 3)], count, 0, (int) (key % 3))));
    }

    @SubscribeEvent
    public void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        SESSIONS.remove(event.player.getUniqueID());
        MACHINES.remove(event.player.getUniqueID());
    }

    /** The server stops; in single player another world may follow. */
    public static void stop() {
        if (worker != null) {
            worker.shutdownNow();
            worker = null;
        }
        SESSIONS.clear();
        MACHINES.clear();
        FINISHED.clear();
        book = null;
        bookWanted = false;
    }
}
