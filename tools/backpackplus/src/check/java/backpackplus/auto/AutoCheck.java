package backpackplus.auto;

import backpackplus.Bags;
import com.cleanroommc.retrosophisticatedbackpacks.capability.BackpackWrapper;
import com.cleanroommc.retrosophisticatedbackpacks.capability.Capabilities;
import it.unimi.dsi.fastutil.ints.Int2LongMap;
import java.util.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.*;
import net.minecraft.item.*;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

public final class AutoCheck {
    public interface Ok { void ok(String name, Object got, Object want); }

    private static Book book;
    private static EntityPlayer player;

    private static ItemStack bagStack(String name) { return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(name))); }

    private static BackpackWrapper bag(String name, ItemStack... in) {
        BackpackWrapper b = bagStack(name).getCapability(Capabilities.BACKPACK_CAPABILITY, null);
        for (ItemStack s : in) if (!Bags.insertAnyway(b, s).isEmpty()) throw new IllegalStateException("не влезло " + s);
        return b;
    }

    private static BackpackWrapper big(ItemStack... in) { return bag("backpackplus:backpack_chaotic", in); }

    private static Plan plan(BackpackWrapper b, ItemStack target, int count, int choice) {
        return new Planner(book, new Stock(book, b), System.nanoTime() + 2_000_000_000L).plan(book.find(target), count, choice);
    }

    private static String list(Int2LongMap m) {
        StringBuilder s = new StringBuilder();
        m.int2LongEntrySet().forEach(e -> s.append(e.getLongValue()).append(' ').append(name(book.protos[e.getIntKey()])).append(", "));
        return s.toString();
    }

    private static String steps(Plan plan) {
        StringBuilder s = new StringBuilder();
        for (Plan.Step x : plan.steps) {
            s.append(x.crafts).append("x ").append(name(book.protos[x.recipe.out])).append('*').append(x.recipe.outCount).append(" из");
            for (Plan.Taken y : x.taken) for (int i = 0; i < y.ids.size(); i++) s.append(' ').append(y.counts.getLong(i)).append(' ').append(name(book.protos[y.ids.getInt(i)]));
            s.append("; ");
        }
        return s.toString();
    }

    private static String name(ItemStack s) { return s.getItem().getRegistryName() + "@" + s.getMetadata() + (s.hasTagCompound() ? "#" : ""); }

    private static long count(BackpackWrapper b, Item i) {
        long n = 0;
        for (int s = 0; s < b.getSlots(); s++) if (b.getStackInSlot(s).getItem() == i) n += b.getStackInSlot(s).getCount();
        return n;
    }

    private static Item item(net.minecraft.block.Block b) { return Item.getItemFromBlock(b); }

    public static void run(EntityPlayer p, Ok t) {
        player = p;
        book = new Book();
        int slices = 0;
        long start = System.nanoTime(), worst = 0;
        for (boolean ready = false; !ready; slices++) {
            long at = System.nanoTime();
            ready = book.build(at + 5_000_000);
            worst = Math.max(worst, System.nanoTime() - at);
        }
        start = start + 0; long arranged = System.nanoTime();
        book.arrange();
        info("сортировка в стороне мс " + (System.nanoTime() - arranged) / 1000000);
        info("книга: рецептов " + book.recipes.size() + ", предметов " + book.size + ", порций " + slices + ", всего мс " + (System.nanoTime() - start) / 1000000 + ", худшая порция мс " + worst / 1000000);

        ItemStack hopper = new ItemStack(Blocks.HOPPER);
        BackpackWrapper b = big(new ItemStack(Blocks.IRON_ORE, 64), new ItemStack(Items.COAL, 64), new ItemStack(Blocks.LOG, 32));
        Plan plan = plan(b, hopper, 3, -1);
        t.ok("цепочка от руды: хватает", plan.enough() + " " + list(plan.missing), "true ");
        t.ok("  выполнено", Crafter.run(book, p, b, plan), "DONE");
        t.ok("  воронки/руда/уголь/брёвна", count(b, item(Blocks.HOPPER)) + "/" + count(b, item(Blocks.IRON_ORE)) + "/" + count(b, Items.COAL) + "/" + count(b, item(Blocks.LOG)), "3/49/62/26");

        b = big(new ItemStack(Items.IRON_INGOT, 2));
        plan = plan(b, hopper, 1, -1);
        t.ok("нехватка: не хватает", plan.enough(), false);
        info("  добыть: " + list(plan.missing));
        t.ok("  выполнение без сырья отклонено, железо цело", Crafter.run(book, p, b, plan) + "/" + count(b, Items.IRON_INGOT), "CHANGED/2");

        b = bag("retro_sophisticated_backpacks:backpack_leather");
        b.getBackpackItemStackHandler().setStackInSlot(0, new ItemStack(Blocks.IRON_BLOCK, 2));
        for (int i = 1; i < b.getSlots(); i++) b.getBackpackItemStackHandler().setStackInSlot(i, new ItemStack(Items.DIAMOND_SWORD, 1, i));
        plan = plan(b, new ItemStack(Items.IRON_INGOT), 9, -1);
        t.ok("нет места", plan.enough() + "/" + Crafter.run(book, p, b, plan) + "/" + count(b, item(Blocks.IRON_BLOCK)) + "/" + count(b, Items.IRON_INGOT) + "/" + count(b, Items.DIAMOND_SWORD), "true/NO_ROOM/2/0/26");

        b = big(new ItemStack(Items.IRON_INGOT, 1));
        plan = plan(b, new ItemStack(Blocks.IRON_BLOCK), 1, -1);
        t.ok("круговой рецепт: не хватает", plan.enough(), false);
        info("  добыть: " + list(plan.missing));
        plan = plan(big(), new ItemStack(Items.IRON_INGOT), 5, -1);
        info("слитки из пустого: " + list(plan.missing));

        b = big();
        for (int i = 0; i < 140; i++) b.getBackpackItemStackHandler().setStackInSlot(i, new ItemStack(Blocks.LOG, 64));
        start = System.nanoTime();
        plan = plan(b, new ItemStack(Blocks.CHEST), 4000, -1);
        long planned = System.nanoTime();
        info(steps(plan));
        t.ok("большой заказ 4000 сундуков", plan.enough() + "/" + Crafter.run(book, p, b, plan) + "/" + count(b, item(Blocks.CHEST)) + "/" + count(b, item(Blocks.LOG)), "true/DONE/4000/960");
        info("  расчёт мс " + (planned - start) / 1000000 + ", выполнение мс " + (System.nanoTime() - planned) / 1000000);

        b = big(new ItemStack(Items.SUGAR, 2), new ItemStack(Items.EGG), new ItemStack(Items.WHEAT, 3));
        for (int i = 10; i < 13; i++) b.getBackpackItemStackHandler().setStackInSlot(i, new ItemStack(Items.MILK_BUCKET));
        plan = plan(b, new ItemStack(Items.CAKE), 1, -1);
        t.ok("вёдра возвращаются", plan.enough() + "/" + Crafter.run(book, p, b, plan) + "/" + count(b, Items.CAKE) + "/" + count(b, Items.BUCKET) + "/" + count(b, Items.MILK_BUCKET), "true/DONE/1/3/0");

        b = big(new ItemStack(Blocks.PLANKS, 1, 0), new ItemStack(Blocks.PLANKS, 3, 2));
        plan = plan(b, new ItemStack(Items.STICK), 8, -1);
        info(steps(plan));
        t.ok("разные доски", plan.enough() + "/" + Crafter.run(book, p, b, plan) + "/" + count(b, Items.STICK) + "/" + count(b, item(Blocks.PLANKS)), "true/DONE/8/0");

        ItemStack named = new ItemStack(Items.IRON_INGOT, 64);
        named.setStackDisplayName("Память");
        b = big(named);
        plan = plan(b, new ItemStack(Blocks.IRON_BLOCK), 1, -1);
        t.ok("именные предметы не трогает", plan.enough(), false);

        b = big(new ItemStack(Blocks.IRON_ORE, 10));
        plan = plan(b, new ItemStack(Items.IRON_INGOT), 10, 0);
        info("без топлива: добыть " + list(plan.missing) + " хватает " + plan.enough());

        int craftsMany = 200;
        for (Book.Recipe x : book.recipes) if (x.recipe != null && x.parts.length == 2 && x.amounts[0] + x.amounts[1] == 2) {
            int a = book.ingredients.get(x.parts[0])[0], c = book.ingredients.get(x.parts[1])[0], tool = book.uses[a] > 20 && book.uses[a] < 100 ? a : c, stuff = tool == a ? c : a;
            if (book.uses[tool] < 20 || book.uses[tool] > 100 || book.uses[stuff] != 0) continue;
            b = big(net.minecraftforge.items.ItemHandlerHelper.copyStackWithSize(book.protos[stuff], craftsMany));
            int tools = (craftsMany + book.uses[tool] - 1) / book.uses[tool];
            for (int i = 0; i < tools; i++) b.getBackpackItemStackHandler().setStackInSlot(100 + i, book.protos[tool].copy());
            plan = plan(b, book.protos[x.out], craftsMany * x.outCount, -1);
            t.ok("износ до конца: " + name(book.protos[tool]) + " x" + tools + " запас " + book.uses[tool], plan.enough() + "/" + Crafter.run(book, p, b, plan) + "/" + count(b, book.protos[stuff].getItem()), "true/DONE/0");
            break;
        }
        for (int shot = 0; shot < 2; shot++) tool(t, shot == 0 ? 1 : 40);

        AutoCraftWrapper w = (AutoCraftWrapper) Bags.upgrade(bagStack("backpackplus:autocraft_upgrade"));
        w.goal = new ItemStack(Blocks.HOPPER);
        w.count = 77;
        w.choice = 1;
        w.hud = false;
        AutoCraftWrapper r = new AutoCraftWrapper();
        r.deserializeNBT(w.serializeNBT());
        t.ok("цель сохраняется", r.goal + "/" + r.count + "/" + r.choice + "/" + r.hud, w.goal + "/77/1/false");
        everything(t);
        crowded();
    }

    /** Several plates with one hammer: the hammer wears and comes back. */
    private static void tool(Ok t, int count) {
        for (Book.Recipe r : book.recipes) {
            for (int part : r.parts) {
                int id = book.ingredients.get(part)[0], uses = book.uses[id];
                if (r.recipe != null && r.parts.length == 2 && uses > 50 && uses != Book.ENDLESS && book.protos[id].isItemStackDamageable() && r.amounts[0] == 1 && r.amounts[1] == 1) {
                    int other = book.ingredients.get(part == r.parts[0] ? r.parts[1] : r.parts[0])[0];
                    if (book.uses[other] != 0) continue;
                    BackpackWrapper b = big(book.protos[id].copy(), net.minecraftforge.items.ItemHandlerHelper.copyStackWithSize(book.protos[other], 64));
                    Plan plan = plan(b, book.protos[r.out], count * r.outCount, -1);
                    Crafter.Result result = Crafter.run(book, player, b, plan);
                    int wear = -1;
                    for (int i = 0; i < b.getSlots(); i++) if (b.getStackInSlot(i).getItem() == book.protos[id].getItem()) wear = b.getStackInSlot(i).getItemDamage();
                    info("инструмент " + name(book.protos[id]) + " запас " + uses + " → " + name(book.protos[r.out]) + " износ " + wear);
                    t.ok("инструмент, крафтов " + count, result + "/" + (wear > 0) + "/" + count(b, book.protos[other].getItem()), "DONE/true/" + (64 - count));
                    return;
                }
            }
        }
        info("инструментов с износом нет");
    }

    /** For many items: put exactly what the goal asks for into an empty backpack, then the craft must work. */
    private static void everything(Ok t) {
        int limit = Integer.getInteger("bp.items", 1500), done = 0, tested = 0, leaf = 0;
        Map<String, Integer> bad = new TreeMap<>();
        List<String> samples = new ArrayList<>();
        long worstPlan = 0, worstRun = 0;
        String slow = "";
        List<Integer> targets = new ArrayList<>();
        for (int i = 0; i < book.byOut.length; i++) if (book.byOut[i] != null) targets.add(i);
        Collections.shuffle(targets, new Random(7));
        for (int target : targets) {
            if (tested >= limit) break;
            ItemStack want = book.protos[target];
            BackpackWrapper b = big();
            long at = System.nanoTime();
            Plan plan = plan(b, want, 3, -1);
            long time = System.nanoTime() - at;
            if (time > worstPlan) { worstPlan = time; slow = name(want); }
            tested++;
            String problem = null, asked = "";
            for (int round = 0; round < 3 && !plan.enough() && problem == null; round++) {
                asked += " [" + list(plan.missing) + "]";
                for (Int2LongMap.Entry e : plan.missing.int2LongEntrySet()) {
                    ItemStack one = book.protos[e.getIntKey()];
                    if (!Bags.insertAnyway(b, net.minecraftforge.items.ItemHandlerHelper.copyStackWithSize(one, (int) e.getLongValue())).isEmpty()) problem = "много сырья";
                }
                plan = plan(b, want, 3, -1);
            }
            if (problem == null && !plan.enough()) problem = "после сбора не хватает";
            if (problem == null) {
                at = System.nanoTime();
                Crafter.Result result = Crafter.run(book, player, b, plan);
                for (int i = 0; i < 12 && (result == Crafter.Result.WRONG_RECIPE || result == Crafter.Result.CHANGED); i++) {
                    plan = plan(b, want, 3, -1);
                    if (!plan.enough()) break;
                    at = System.nanoTime();
                    result = Crafter.run(book, player, b, plan);
                }
                long ran = System.nanoTime() - at;
                if (ran > 30_000_000) info("долго " + ran / 1000000 + " мс " + name(want) + " шагов " + plan.steps.size() + " крафтов " + plan.steps.stream().mapToLong(x -> x.crafts).sum());
                worstRun = Math.max(worstRun, ran);
                if (result != Crafter.Result.DONE) problem = "итог " + result;
                else if (count(b, want.getItem()) < 3 && b.getBackpackItemStackHandler().isItemValid(0, want)) problem = "итог меньше";
            }
            player.inventory.clear();
            if (problem == null) done++;
            else {
                bad.merge(problem, 1, Integer::sum);
                if (bad.get(problem) <= 12) samples.add(problem + ": " + name(want) + " просил" + asked + " ещё " + list(plan.missing) + " рецепт " + (plan.recipe == null || plan.recipe.recipe == null ? "печь" : plan.recipe.recipe.getRegistryName() + " " + plan.recipe.recipe.getClass().getName()));
            }
        }
        samples.forEach(AutoCheck::info);
        info("все предметы: проверено " + tested + ", собралось " + done + ", " + bad + ", худший расчёт мс " + worstPlan / 1000000 + " " + slow + ", худшее выполнение мс " + worstRun / 1000000);
        t.ok("собирается не меньше 97%", done * 100 >= tested * 97, true);
    }

    /** A backpack full of different things: the search has much to try. */
    private static void crowded() {
        Random random = new Random(3);
        List<Integer> targets = new ArrayList<>();
        for (int i = 0; i < book.byOut.length; i++) if (book.byOut[i] != null) targets.add(i);
        long worst = 0, sum = 0, reading = 0;
        int rough = 0, enough = 0, n = 0, broken = 0;
        String slow = "";
        for (int fill = 0; fill < 10; fill++) {
            BackpackWrapper b = big();
            for (int i = 0; i < 280; i++) {
                ItemStack s = book.protos[random.nextInt(book.byOut.length)];
                if (b.getBackpackItemStackHandler().isItemValid(i, s)) b.getBackpackItemStackHandler().setStackInSlot(i, net.minecraftforge.items.ItemHandlerHelper.copyStackWithSize(s, s.getMaxStackSize()));
            }
            NBTTagCompound saved = (NBTTagCompound) b.serializeNBT();
            for (int i = 0; i < 100; i++, n++) {
                int target = targets.get(random.nextInt(targets.size()));
                long at = System.nanoTime();
                Stock stock = new Stock(book, b);
                reading = Math.max(reading, System.nanoTime() - at);
                at = System.nanoTime();
                Plan plan = new Planner(book, stock, at + 2_000_000_000L).plan(target, 1 + random.nextInt(200), -1);
                long time = System.nanoTime() - at;
                sum += time;
                if (time > worst) { worst = time; slow = name(book.protos[target]); }
                if (plan.rough) rough++;
                if (plan.enough()) {
                    enough++;
                    Crafter.Result result = Crafter.run(book, player, b, plan);
                    if (result != Crafter.Result.DONE && result != Crafter.Result.NO_ROOM) { broken++; info("полный рюкзак: " + result + " " + name(book.protos[target]) + " " + steps(plan)); }
                    b.deserializeNBT(saved);
                }
            }
        }
        info("полный рюкзак: заказов " + n + ", хватило " + enough + ", сбоев " + broken + ", неполных расчётов " + rough + ", расчёт в среднем мс " + sum / n / 1000000 + ", худший мс " + worst / 1000000 + " " + slow + ", чтение рюкзака на сервере худшее мкс " + reading / 1000);
    }

    private static void info(String s) { System.out.println("BPCHECK info " + s); }
}
