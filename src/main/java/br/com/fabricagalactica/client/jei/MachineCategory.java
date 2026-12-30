package br.com.fabricagalactica.client.jei;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.block.MachineType;
import br.com.fabricagalactica.recipe.ProcessingRecipe;
import br.com.fabricagalactica.registry.ModRegistry;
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
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Uma aba do JEI por máquina: ingredientes, seta, produto, tempo e energia. */
class MachineCategory implements IRecipeCategory<ProcessingRecipe> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "textures/gui/machine.png");
    private static final int WIDTH = 124;
    private static final int HEIGHT = 34;
    private static final int OUTPUT_X = 100;

    private final MachineType machine;
    private final RecipeType<ProcessingRecipe> type;
    private final IDrawable background;
    private final IDrawable icon;
    private final IDrawable slot;
    private final IDrawable arrow;

    MachineCategory(MachineType machine, RecipeType<ProcessingRecipe> type, IGuiHelper gui) {
        this.machine = machine;
        this.type = type;
        this.background = gui.createBlankDrawable(WIDTH, HEIGHT);
        this.icon = gui.createDrawableItemStack(new ItemStack(ModRegistry.MACHINES.get(machine).get()));
        this.slot = gui.createDrawable(TEXTURE, 176, 70, 18, 18);
        this.arrow = gui.createDrawable(TEXTURE, 176, 0, 24, 16);
    }

    private static int inputX(int index) {
        return 1 + index * 20;
    }

    @Override
    public RecipeType<ProcessingRecipe> getRecipeType() {
        return type;
    }

    @Override
    public Component getTitle() {
        return ModRegistry.MACHINES.get(machine).get().getName();
    }

    /** O JEI tira a largura e a altura daqui. */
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
    public void setRecipe(IRecipeLayoutBuilder builder, ProcessingRecipe recipe, IFocusGroup focuses) {
        for (int i = 0; i < recipe.ingredients().size(); i++) {
            builder.addSlot(RecipeIngredientRole.INPUT, inputX(i), 1)
                    .addItemStacks(List.of(recipe.ingredients().get(i).getItems()));
        }
        builder.addSlot(RecipeIngredientRole.OUTPUT, OUTPUT_X, 1).addItemStack(recipe.result());
    }

    @Override
    public void draw(ProcessingRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        for (int i = 0; i < recipe.ingredients().size(); i++) {
            slot.draw(graphics, inputX(i) - 1, 0);
        }
        slot.draw(graphics, OUTPUT_X - 1, 0);
        arrow.draw(graphics, 68, 1);
        String seconds = String.valueOf(recipe.time() / 20.0F);
        graphics.drawString(Minecraft.getInstance().font, Component.translatable("jei.fabrica_galactica.cost",
                seconds, (long) recipe.time() * recipe.energyPerTick()), 0, 24, 0x404040, false);
    }
}
