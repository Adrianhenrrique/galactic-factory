package br.com.fabricagalactica.client.jei;

import br.com.fabricagalactica.item.LiquidItem;
import br.com.fabricagalactica.menu.EngraverMenu;
import br.com.fabricagalactica.menu.TerminalMenu;
import br.com.fabricagalactica.net.Packets;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.storage.PatternData;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.recipe.transfer.IUniversalRecipeTransferHandler;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;

/** O botão + do JEI nos nossos aparelhos. */
final class TransferHandlers {
    /** Opções por casa que vão ao servidor. Etiquetas grandes, como a de tábuas, têm dezenas. */
    private static final int OPTIONS = 16;

    private TransferHandlers() {}

    /** Terminal de Criação: puxa da rede e do inventário para a bancada. */
    record Bench(IRecipeTransferHandlerHelper helper) implements IRecipeTransferHandler<TerminalMenu, RecipeHolder<CraftingRecipe>> {
        @Override
        public Class<? extends TerminalMenu> getContainerClass() {
            return TerminalMenu.class;
        }

        @Override
        public Optional<MenuType<TerminalMenu>> getMenuType() {
            return Optional.of(ModRegistry.TERMINAL_MENU.get());
        }

        @Override
        public RecipeType<RecipeHolder<CraftingRecipe>> getRecipeType() {
            return RecipeTypes.CRAFTING;
        }

        @Override
        public IRecipeTransferError transferRecipe(TerminalMenu menu, RecipeHolder<CraftingRecipe> recipe, IRecipeSlotsView view, Player player, boolean max, boolean doTransfer) {
            // Com Ctrl, ou no terminal sem bancada, a receita é ensinada para a rede.
            if (!menu.crafting() || Screen.hasControlDown()) {
                return teach(menu, true, view, doTransfer);
            }
            List<IRecipeSlotView> missing = new ArrayList<>();
            List<List<ItemStack>> grid = new ArrayList<>();
            for (IRecipeSlotView slot : view.getSlotViews(RecipeIngredientRole.INPUT)) {
                List<ItemStack> options = slot.getItemStacks().toList();
                // Primeiro o que existe: a lista vai cortada.
                List<ItemStack> here = options.stream().filter(stack -> has(menu, player, stack))
                        .sorted(Comparator.comparingLong(stack -> -count(menu, stack))).toList();
                if (!options.isEmpty() && here.isEmpty()) {
                    missing.add(slot);
                }
                grid.add((here.isEmpty() ? options : here).stream().limit(OPTIONS).map(stack -> stack.copyWithCount(1)).toList());
            }
            if (doTransfer) {
                PacketDistributor.sendToServer(new Packets.Recipe(menu.containerId, max ? Packets.FILL_MOST : Packets.FILL, false, grid.subList(0, Math.min(PatternData.GRID, grid.size())), List.of()));
                return null;
            }
            // Avisa o que falta, mas deixa montar o resto.
            return missing.isEmpty() ? new Hint("jei.fill") : new Partial(missing);
        }

        private static long count(TerminalMenu menu, ItemStack stack) {
            TerminalMenu.Entry entry = menu.find(stack);
            return entry == null ? 0 : entry.count();
        }

        private static boolean has(TerminalMenu menu, Player player, ItemStack stack) {
            return count(menu, stack) > 0 || player.getInventory().hasAnyMatching(there -> ItemStack.isSameItemSameComponents(there, stack));
        }
    }

    /** Terminais: receitas de máquina, de qualquer mod, viram padrão em um Tecelão. */
    record Teach(IRecipeTransferHandlerHelper helper) implements IUniversalRecipeTransferHandler<TerminalMenu> {
        @Override
        public Class<? extends TerminalMenu> getContainerClass() {
            return TerminalMenu.class;
        }

        @Override
        public Optional<MenuType<TerminalMenu>> getMenuType() {
            return Optional.of(ModRegistry.TERMINAL_MENU.get());
        }

        @Override
        public IRecipeTransferError transferRecipe(TerminalMenu menu, Object recipe, IRecipeSlotsView view, Player player, boolean max, boolean doTransfer) {
            IRecipeTransferError error = teach(menu, recipe instanceof RecipeHolder<?> holder && holder.value() instanceof CraftingRecipe, view, doTransfer);
            return error instanceof Partial ? helper.createUserErrorWithTooltip(Component.translatable("gui.fabrica_galactica.archive.jei.pattern")) : error;
        }
    }

    private static IRecipeTransferError teach(TerminalMenu menu, boolean bench, IRecipeSlotsView view, boolean doTransfer) {
        List<ItemStack> inputs = Engrave.shown(view, RecipeIngredientRole.INPUT, bench);
        List<ItemStack> outputs = Engrave.shown(view, RecipeIngredientRole.OUTPUT, false);
        if (inputs.stream().allMatch(ItemStack::isEmpty) || outputs.isEmpty() || inputs.size() > PatternData.GRID) {
            return new Partial(List.of());
        }
        if (doTransfer) {
            PacketDistributor.sendToServer(new Packets.Recipe(menu.containerId, Packets.TEACH, !bench, inputs.stream().map(stack -> stack.isEmpty() ? List.<ItemStack>of() : List.of(stack)).toList(),
                    outputs.subList(0, Math.min(PatternData.OUTPUTS, outputs.size()))));
            return null;
        }
        return new Hint("jei.teach");
    }

    /** Nada impede: só conta o que o botão faz. */
    private record Hint(String key) implements IRecipeTransferError {
        @Override
        public Type getType() {
            return Type.COSMETIC;
        }

        @Override
        public int getButtonHighlightColor() {
            return 0;
        }

        @Override
        public void getTooltip(ITooltipBuilder tooltip) {
            for (String line : Component.translatable("gui.fabrica_galactica.archive." + key).getString().split("\n")) {
                tooltip.add(Component.literal(line));
            }
        }
    }

    /** Falta algum item: o botão fica laranja e as casas que faltam, vermelhas. */
    private record Partial(List<IRecipeSlotView> missing) implements IRecipeTransferError {
        @Override
        public Type getType() {
            return Type.COSMETIC;
        }

        @Override
        public int getButtonHighlightColor() {
            return 0x80FFA500;
        }

        @Override
        public void getTooltip(ITooltipBuilder tooltip) {
            tooltip.add(Component.translatable("gui.fabrica_galactica.archive." + (missing.isEmpty() ? "jei.pattern" : "jei.partial")));
        }

        @Override
        public void showError(net.minecraft.client.gui.GuiGraphics graphics, int mouseX, int mouseY, IRecipeSlotsView view, int recipeX, int recipeY) {
            graphics.pose().pushPose();
            graphics.pose().translate(recipeX, recipeY, 0);
            missing.forEach(slot -> slot.drawHighlight(graphics, 0x66FF0000));
            graphics.pose().popPose();
        }
    }

    /** Gravador: qualquer receita de qualquer mod vira desenho. */
    record Engrave(IRecipeTransferHandlerHelper helper) implements IUniversalRecipeTransferHandler<EngraverMenu> {
        @Override
        public Class<? extends EngraverMenu> getContainerClass() {
            return EngraverMenu.class;
        }

        @Override
        public Optional<MenuType<EngraverMenu>> getMenuType() {
            return Optional.of(ModRegistry.ENGRAVER_MENU.get());
        }

        @Override
        public IRecipeTransferError transferRecipe(EngraverMenu menu, Object recipe, IRecipeSlotsView view, Player player, boolean max, boolean doTransfer) {
            boolean bench = recipe instanceof RecipeHolder<?> holder && holder.value() instanceof CraftingRecipe;
            List<ItemStack> inputs = shown(view, RecipeIngredientRole.INPUT, bench);
            List<ItemStack> outputs = shown(view, RecipeIngredientRole.OUTPUT, false);
            if (inputs.stream().allMatch(ItemStack::isEmpty) || outputs.isEmpty() || inputs.size() > PatternData.GRID) {
                return helper.createUserErrorWithTooltip(Component.translatable("gui.fabrica_galactica.archive.jei.pattern"));
            }
            if (doTransfer) {
                PacketDistributor.sendToServer(new Packets.Recipe(menu.containerId, Packets.FILL, !bench, inputs.stream().map(stack -> stack.isEmpty() ? List.<ItemStack>of() : List.of(stack)).toList(),
                        outputs.subList(0, Math.min(PatternData.OUTPUTS, outputs.size()))));
            }
            return null;
        }

        private static ItemStack liquid(IRecipeSlotView slot) {
            return slot.getDisplayedIngredient(NeoForgeTypes.FLUID_STACK).or(() -> slot.getIngredients(NeoForgeTypes.FLUID_STACK).findFirst())
                    .filter(fluid -> !fluid.isEmpty()).map(fluid -> LiquidItem.units(fluid, fluid.getAmount())).orElse(ItemStack.EMPTY);
        }

        /** Na bancada o lugar importa, então casas vazias ficam. */
        static List<ItemStack> shown(IRecipeSlotsView view, RecipeIngredientRole role, boolean keepEmpty) {
            return view.getSlotViews(role).stream().map(slot -> slot.getDisplayedItemStack().or(() -> slot.getItemStacks().findFirst()).map(ItemStack::copy).orElseGet(() -> keepEmpty ? ItemStack.EMPTY : liquid(slot)))
                    .filter(stack -> keepEmpty || !stack.isEmpty()).toList();
        }
    }
}
