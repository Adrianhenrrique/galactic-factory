package br.com.fabricagalactica.client.jei;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.block.GadgetBlock;
import br.com.fabricagalactica.block.MachineTier;
import br.com.fabricagalactica.block.MachineType;
import br.com.fabricagalactica.client.EngraverScreen;
import br.com.fabricagalactica.client.MachineScreen;
import br.com.fabricagalactica.client.PortScreen;
import br.com.fabricagalactica.client.StarScreen;
import br.com.fabricagalactica.client.TerminalScreen;
import br.com.fabricagalactica.item.LiquidItem;
import br.com.fabricagalactica.recipe.ProcessingRecipe;
import br.com.fabricagalactica.registry.ModRegistry;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.runtime.IClickableIngredient;
import mezz.jei.api.runtime.IIngredientManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

/** Só é carregada pelo próprio JEI, então o mod continua funcionando sem ele. */
@JeiPlugin
public class JeiIntegration implements IModPlugin {
    private static final Map<MachineType, RecipeType<ProcessingRecipe>> TYPES = new EnumMap<>(MachineType.class);

    static {
        for (MachineType machine : MachineType.values()) {
            TYPES.put(machine, RecipeType.create(FabricaGalactica.ID, machine.getSerializedName(), ProcessingRecipe.class));
        }
    }

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, "jei");
    }

    /** Sem isto o JEI trataria os três níveis de uma máquina como o mesmo item. */
    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        ISubtypeInterpreter<ItemStack> byTier = new ISubtypeInterpreter<>() {
            @Override
            public Object getSubtypeData(ItemStack stack, UidContext context) {
                MachineTier tier = MachineTier.of(stack);
                return tier == MachineTier.BASIC ? null : tier;
            }

            @Override
            public String getLegacyStringSubtypeInfo(ItemStack stack, UidContext context) {
                return MachineTier.of(stack).modelSuffix(false);
            }
        };
        ModRegistry.MACHINES.values().forEach(machine -> registration.registerSubtypeInterpreter(machine.asItem(), byTier));
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        TYPES.forEach((machine, type) -> registration.addRecipeCategories(
                new MachineCategory(machine, type, registration.getJeiHelpers().getGuiHelper())));
        registration.addRecipeCategories(new StructureCategory(registration.getJeiHelpers().getGuiHelper()),
                new StarCategory(registration.getJeiHelpers().getGuiHelper()), new CondenserCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        List<ProcessingRecipe> recipes = Minecraft.getInstance().level.getRecipeManager()
                .getAllRecipesFor(ModRegistry.PROCESSING.get()).stream().map(RecipeHolder::value).toList();
        TYPES.forEach((machine, type) -> registration.addRecipes(type,
                recipes.stream().filter(recipe -> recipe.machine() == machine).toList()));
        registration.addRecipes(StructureCategory.TYPE, StructureCategory.structures());
        registration.addRecipes(StarCategory.TYPE, StarCategory.uses());
        registration.addRecipes(CondenserCategory.TYPE, CondenserCategory.all());
        // O que não sai de receita precisa ser contado em texto.
        registration.addIngredientInfo(new ItemStack(ModRegistry.DARK_MATTER.get()), VanillaTypes.ITEM_STACK,
                Component.translatable("jei.fabrica_galactica.dark_matter"));
        registration.addIngredientInfo(new ItemStack(ModRegistry.STAR_CHAMBER.get()), VanillaTypes.ITEM_STACK,
                Component.translatable("jei.fabrica_galactica.star_chamber"));
        registration.addIngredientInfo(new ItemStack(ModRegistry.STAR_GEODE.get()), VanillaTypes.ITEM_STACK,
                Component.translatable("jei.fabrica_galactica.star_geode"));
        registration.addIngredientInfo(new ItemStack(ModRegistry.STAR_CRYSTAL.get()), VanillaTypes.ITEM_STACK,
                Component.translatable("jei.fabrica_galactica.star_crystal"));
        registration.addIngredientInfo(new ItemStack(ModRegistry.METEORITE.get()), VanillaTypes.ITEM_STACK,
                Component.translatable("jei.fabrica_galactica.meteorite"));
        for (var ore : List.of(ModRegistry.STARDUST_ORE, ModRegistry.DEEPSLATE_STARDUST_ORE, ModRegistry.SOLAR_ORE, ModRegistry.VOID_ORE)) {
            String name = ore == ModRegistry.DEEPSLATE_STARDUST_ORE ? ModRegistry.STARDUST_ORE.getId().getPath() : ore.getId().getPath();
            registration.addIngredientInfo(new ItemStack(ore.get()), VanillaTypes.ITEM_STACK, Component.translatable("jei.fabrica_galactica." + name));
        }
        registration.addIngredientInfo(new ItemStack(ModRegistry.SOLAR_EMBER.get()), VanillaTypes.ITEM_STACK, Component.translatable("jei.fabrica_galactica.solar_ore"));
        registration.addIngredientInfo(new ItemStack(ModRegistry.VOID_SHARD.get()), VanillaTypes.ITEM_STACK, Component.translatable("jei.fabrica_galactica.void_ore"));
        kitInfo(registration, MachineTier.STELLAR, ModRegistry.STELLAR_KIT.get(), "jei.fabrica_galactica.stellar_kit");
        kitInfo(registration, MachineTier.GALACTIC, ModRegistry.GALACTIC_KIT.get(), "jei.fabrica_galactica.galactic_kit");
    }

    /** O mesmo texto no kit e nas máquinas que ele faz. */
    private static void kitInfo(IRecipeRegistration registration, MachineTier tier, Item kit, String key) {
        List<ItemStack> stacks = Stream.concat(Stream.of(new ItemStack(kit)), ModRegistry.MACHINES.values().stream().map(tier::stack)).toList();
        registration.addIngredientInfo(stacks, VanillaTypes.ITEM_STACK, Component.translatable(key));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        TYPES.forEach((machine, type) -> registration.addRecipeCatalyst(
                new ItemStack(ModRegistry.MACHINES.get(machine).get()), type));
        registration.addRecipeCatalyst(new ItemStack(ModRegistry.GADGETS.get(GadgetBlock.Kind.CONDENSER).get()), CondenserCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModRegistry.DWARF_REACTOR.get()), StructureCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModRegistry.STAR_CHAMBER.get()), StructureCategory.TYPE, StarCategory.TYPE);
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(new TransferHandlers.Bench(registration.getTransferHelper()), RecipeTypes.CRAFTING);
        registration.addUniversalRecipeTransferHandler(new TransferHandlers.Teach(registration.getTransferHelper()));
        registration.addUniversalRecipeTransferHandler(new TransferHandlers.Engrave(registration.getTransferHelper()));
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        IIngredientManager ingredients = registration.getJeiHelpers().getIngredientManager();
        registration.addGuiContainerHandler(TerminalScreen.class, new IGuiContainerHandler<TerminalScreen>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(TerminalScreen screen) {
                return screen.sideAreas();
            }

            /** R e U funcionam nos itens da lista, que não são slots. */
            @Override
            public Optional<IClickableIngredient<?>> getClickableIngredientUnderMouse(TerminalScreen screen, double mouseX, double mouseY) {
                ItemStack stack = screen.stackAt(mouseX, mouseY);
                if (LiquidItem.is(stack)) {
                    return ingredients.createClickableIngredient(NeoForgeTypes.FLUID_STACK, LiquidItem.fluid(stack).copyWithAmount(1000), screen.areaAt(mouseX, mouseY), true).map(found -> found);
                }
                return stack.isEmpty() ? Optional.empty()
                        : ingredients.createClickableIngredient(VanillaTypes.ITEM_STACK, stack, screen.areaAt(mouseX, mouseY), true).map(found -> found);
            }
        });
        registration.addGhostIngredientHandler(EngraverScreen.class, new SampleDrag<>());
        registration.addGhostIngredientHandler(PortScreen.class, new SampleDrag<>());
        registration.addGuiContainerHandler(MachineScreen.class, new IGuiContainerHandler<MachineScreen>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(MachineScreen screen) {
                return List.of(screen.upgradeArea(), screen.sidesArea());
            }

            /** Clicar na seta abre as receitas da máquina. */
            @Override
            public Collection<IGuiClickableArea> getGuiClickableAreas(MachineScreen screen, double mouseX, double mouseY) {
                return List.of(IGuiClickableArea.createBasic(87, 35, 24, 16, TYPES.get(screen.getMenu().machine())));
            }
        });
        registration.addRecipeClickArea(StarScreen.class, 114, 48, 24, 14, StructureCategory.TYPE, StarCategory.TYPE);
    }
}
