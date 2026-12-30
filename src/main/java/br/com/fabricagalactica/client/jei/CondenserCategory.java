package br.com.fabricagalactica.client.jei;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.block.GadgetBlock;
import br.com.fabricagalactica.fluid.Condensing;
import br.com.fabricagalactica.registry.ModRegistry;
import java.util.Comparator;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** O que o Condensador derrete e em quê. */
class CondenserCategory implements IRecipeCategory<CondenserCategory.Melt> {
    record Melt(ItemStack input, Condensing recipe) {}

    static final RecipeType<Melt> TYPE = RecipeType.create(FabricaGalactica.ID, "cosmic_condenser", Melt.class);

    private final IDrawable background;
    private final IDrawable icon;
    private final IDrawable slot;
    private final IDrawable arrow;

    CondenserCategory(IGuiHelper gui) {
        background = gui.createBlankDrawable(120, 38);
        icon = gui.createDrawableItemStack(new ItemStack(ModRegistry.GADGETS.get(GadgetBlock.Kind.CONDENSER).get()));
        slot = gui.createDrawable(ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "textures/gui/machine.png"), 176, 70, 18, 18);
        arrow = gui.getRecipeArrow();
    }

    static List<Melt> all() {
        return BuiltInRegistries.ITEM.getDataMap(Condensing.MAP).entrySet().stream()
                .map(entry -> new Melt(new ItemStack(BuiltInRegistries.ITEM.get(entry.getKey())), entry.getValue()))
                .sorted(Comparator.comparing((Melt melt) -> BuiltInRegistries.FLUID.getKey(melt.recipe().fluid()).toString()).thenComparingInt(melt -> melt.recipe().amount()))
                .toList();
    }

    @Override
    public RecipeType<Melt> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("block.fabrica_galactica.cosmic_condenser");
    }

    @Override
    @SuppressWarnings("removal")
    public IDrawable getBackground() {
        return background;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Melt melt, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 11, 5).addItemStack(melt.input());
        builder.addSlot(RecipeIngredientRole.OUTPUT, 81, 5).setFluidRenderer(melt.recipe().amount(), false, 16, 16)
                .addFluidStack(melt.recipe().fluid(), melt.recipe().amount());
    }

    @Override
    public void draw(Melt melt, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        slot.draw(graphics, 10, 4);
        slot.draw(graphics, 80, 4);
        arrow.draw(graphics, 42, 5);
        String text = String.format("%,d mB   %,d FE", melt.recipe().amount(), melt.recipe().energy());
        graphics.drawString(Minecraft.getInstance().font, text, 4, 28, 0x404040, false);
    }
}
