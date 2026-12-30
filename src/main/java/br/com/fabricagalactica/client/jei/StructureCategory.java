package br.com.fabricagalactica.client.jei;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.client.ChamberModel;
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
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Como montar a Câmara Estelar: a estrutura em 3D, subindo camada por camada até ficar pronta. */
class StructureCategory implements IRecipeCategory<StructureCategory.Structure> {
    record Structure(List<ItemStack> blocks) {}

    static final RecipeType<Structure> TYPE = RecipeType.create(FabricaGalactica.ID, "star_structure", Structure.class);
    private static final int WIDTH = 160;
    private static final int HEIGHT = 118;

    private final IDrawable background;
    private final IDrawable icon;
    private final IDrawable slot;

    StructureCategory(IGuiHelper gui) {
        background = gui.createBlankDrawable(WIDTH, HEIGHT);
        icon = gui.createDrawableItemStack(new ItemStack(ModRegistry.STELLAR_FRAME.get()));
        slot = gui.createDrawable(ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "textures/gui/machine.png"), 176, 70, 18, 18);
    }

    static List<Structure> structures() {
        return List.of(new Structure(List.of(new ItemStack(ModRegistry.STAR_CHAMBER.get()),
                new ItemStack(ModRegistry.STELLAR_FRAME.get(), 44), new ItemStack(ModRegistry.NEBULA_GLASS.get(), 53))));
    }

    @Override
    public RecipeType<Structure> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.fabrica_galactica.structure");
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
    public void setRecipe(IRecipeLayoutBuilder builder, Structure structure, IFocusGroup focuses) {
        for (int i = 0; i < structure.blocks().size(); i++) {
            builder.addSlot(RecipeIngredientRole.INPUT, 1, 20 + i * 24).addItemStack(structure.blocks().get(i));
        }
    }

    @Override
    public void draw(Structure structure, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        for (int i = 0; i < structure.blocks().size(); i++) {
            slot.draw(graphics, 0, 19 + i * 24);
        }
        // Cinco camadas, uma por vez, e depois a câmara pronta por mais tempo.
        int step = (int) (Util.getMillis() / 1200 % 9);
        int layer = step < 5 ? step + 1 : 0;
        graphics.fill(26, 0, WIDTH, HEIGHT - 12, 0xFF140F2B);
        ChamberModel.draw(graphics, 26 + (WIDTH - 26) / 2F, (HEIGHT - 12) / 2F + 5, 12, Util.getMillis() / 40F % 360, layer);
        Component text = layer == 0 ? Component.translatable("guide.fabrica_galactica.whole") : Component.translatable("guide.fabrica_galactica.layer", layer);
        var font = Minecraft.getInstance().font;
        graphics.drawString(font, text, 26 + (WIDTH - 26 - font.width(text)) / 2, HEIGHT - 9, 0x404040, false);
    }
}
