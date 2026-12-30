package br.com.fabricagalactica.client.jei;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.block.StarStage;
import br.com.fabricagalactica.block.entity.StarFuel;
import br.com.fabricagalactica.registry.ModRegistry;
import java.util.ArrayList;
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
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** O que a Câmara Estelar usa e solta: aparece com a tecla de usos (U) no Controlador. */
class StarCategory implements IRecipeCategory<StarCategory.Use> {
    /** Uma ficha: o que entra, o que sai e o texto ao lado. */
    record Use(List<ItemStack> inputs, ItemStack output, Component text) {}

    static final RecipeType<Use> TYPE = RecipeType.create(FabricaGalactica.ID, "star_chamber", Use.class);
    private static final int WIDTH = 160;
    private static final int HEIGHT = 52;
    private static final int TEXT_X = 44;

    private final IDrawable background;
    private final IDrawable icon;
    private final IDrawable slot;

    StarCategory(IGuiHelper gui) {
        background = gui.createBlankDrawable(WIDTH, HEIGHT);
        icon = gui.createDrawableItemStack(new ItemStack(ModRegistry.STAR_LAMP.get()));
        slot = gui.createDrawable(ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "textures/gui/machine.png"), 176, 70, 18, 18);
    }

    static List<Use> uses() {
        List<Use> uses = new ArrayList<>();
        for (ItemStack stack : StarFuel.all()) {
            int mass = StarFuel.mass(stack);
            uses.add(new Use(List.of(stack), ItemStack.EMPTY, Component.translatable("jei.fabrica_galactica.star.fuel", mass,
                    Math.ceilDiv(StarStage.PROTOSTAR.minMass(), mass), StarStage.PROTOSTAR.power(),
                    Math.ceilDiv(StarStage.RED_GIANT.minMass(), mass), StarStage.RED_GIANT.power())));
        }
        uses.add(new Use(List.of(), new ItemStack(ModRegistry.DARK_MATTER.get(), 8),
                Component.translatable("jei.fabrica_galactica.star.hole", (int) StarStage.COLLAPSE_MASS)));
        return uses;
    }

    @Override
    public RecipeType<Use> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("config.jade.plugin_fabrica_galactica.star");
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
    public void setRecipe(IRecipeLayoutBuilder builder, Use use, IFocusGroup focuses) {
        for (int i = 0; i < use.inputs().size(); i++) {
            builder.addSlot(RecipeIngredientRole.INPUT, 1 + i * 20, 17).addItemStack(use.inputs().get(i));
        }
        if (!use.output().isEmpty()) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, 1, 17).addItemStack(use.output());
        }
    }

    @Override
    public void draw(Use use, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        int count = use.output().isEmpty() ? use.inputs().size() : 1;
        for (int i = 0; i < count; i++) {
            slot.draw(graphics, i * 20, 16);
        }
        var font = Minecraft.getInstance().font;
        int x = count > 1 ? TEXT_X : 24;
        int y = 0;
        for (String part : use.text().getString().split("\n")) {
            for (FormattedCharSequence line : font.split(Component.literal(part), WIDTH - x)) {
                graphics.drawString(font, line, x, y, 0x404040, false);
                y += 10;
            }
        }
    }
}
