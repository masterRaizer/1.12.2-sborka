package blackbox.client;

import blackbox.core.BB;
import mezz.jei.api.IJeiRuntime;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JEIPlugin;
import mezz.jei.api.recipe.IRecipeWrapper;
import mezz.jei.gui.recipes.RecipeLayout;
import mezz.jei.gui.recipes.RecipesGui;
import mezz.jei.input.MouseHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

/** Loaded by JEI only, so the mod works without it. */
@JEIPlugin
public class JeiSvyaz implements IModPlugin {
    private static Field layouts, wrapper;
    private static RecipeLayout lastLayout;
    private static String lastText = "";

    @Override public void onRuntimeAvailable(IJeiRuntime jei) {
        if (!BB.on()) return;
        Navedenie.sources.clear();
        Navedenie.sources.add(() -> Minecraft.getMinecraft().currentScreen instanceof RecipesGui ? jei.getRecipesGui().getIngredientUnderMouse() : null);
        Navedenie.sources.add(() -> jei.getIngredientListOverlay().getIngredientUnderMouse());
        Navedenie.sources.add(() -> jei.getBookmarkOverlay().getIngredientUnderMouse());
        try {
            layouts = RecipesGui.class.getDeclaredField("recipeLayouts");
            layouts.setAccessible(true);
            wrapper = RecipeLayout.class.getDeclaredField("recipeWrapper");
            wrapper.setAccessible(true);
            Navedenie.recipe = JeiSvyaz::recipe;
        } catch (NoSuchFieldException e) { BB.line("Другая версия JEI, рецепт под курсором записываться не будет"); }
    }

    private static String recipe() {
        if (!(Minecraft.getMinecraft().currentScreen instanceof RecipesGui)) return "";
        try {
            int x = MouseHelper.getX(), y = MouseHelper.getY();
            for (RecipeLayout l : (List<RecipeLayout>) layouts.get(Minecraft.getMinecraft().currentScreen)) {
                if (!l.isMouseOver(x, y)) continue;
                if (l == lastLayout) return lastText;
                lastLayout = l;
                IRecipeWrapper w = (IRecipeWrapper) wrapper.get(l);
                StringBuilder s = new StringBuilder("раздел ").append(l.getRecipeCategory().getUid()).append(", рецепт ").append(w.getClass().getName()).append(", состав:");
                for (Map.Entry<Integer, ? extends mezz.jei.api.gui.IGuiIngredient<ItemStack>> e : l.getItemStacks().getGuiIngredients().entrySet()) {
                    ItemStack i = e.getValue().getDisplayedIngredient();
                    if (i != null && s.length() < 1500) s.append(' ').append(e.getKey()).append(e.getValue().isInput() ? "=" : " (итог)=").append(i.getItem().getRegistryName()).append(':').append(i.getItemDamage()).append('x').append(i.getCount());
                }
                return lastText = s.toString();
            }
        } catch (IllegalAccessException e) { throw new IllegalStateException(e); }
        lastLayout = null;
        return "";
    }
}
