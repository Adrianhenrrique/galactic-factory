package br.com.fabricagalactica.block.entity;

import br.com.fabricagalactica.block.MachineType;
import br.com.fabricagalactica.item.LiquidItem;
import br.com.fabricagalactica.menu.EngraverMenu;
import br.com.fabricagalactica.menu.Samples;
import br.com.fabricagalactica.recipe.ProcessingRecipe;
import br.com.fabricagalactica.registry.ModRegistry;
import br.com.fabricagalactica.storage.ItemKey;
import br.com.fabricagalactica.storage.PatternData;
import br.com.fabricagalactica.storage.StorageNetwork;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Grava receitas em padrões. A grade é só um desenho: nenhum item é gasto além do padrão vazio. */
public class EngraverBlockEntity extends NetworkNodeBlockEntity implements MenuProvider {
    public static final int BLANK = 0;
    public static final int RESULT = 1;
    /** Nove casas de entrada e depois três de saída. */
    public static final int SAMPLES = PatternData.GRID + PatternData.OUTPUTS;

    private final ItemStackHandler items = new ItemStackHandler(2) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == BLANK && stack.is(ModRegistry.BLANK_PATTERN.get());
        }
    };
    private final Samples samples = new Samples(SAMPLES);
    private boolean machine;
    private boolean loose;
    /** 0: não reconheceu; 1: bancada; daí em diante, a máquina do mod que faz a receita. */
    private int known;

    public EngraverBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.ENGRAVER_BE.get(), pos, state);
    }

    public ItemStackHandler items() {
        return items;
    }

    public Samples samples() {
        return samples;
    }

    public boolean machine() {
        return machine;
    }

    /** O próximo padrão ignora encantamentos, gasto e outros dados. */
    public boolean loose() {
        return loose;
    }

    public void setLoose(boolean loose) {
        this.loose = loose;
        setChanged();
    }

    public int known() {
        return known;
    }

    public void setMachine(boolean machine) {
        if (this.machine != machine) {
            this.machine = machine;
            for (int i = 0; i < SAMPLES; i++) {
                ItemStack stack = samples.getItem(i);
                samples.setItem(i, i >= PatternData.GRID || LiquidItem.is(stack) ? ItemStack.EMPTY : stack.isEmpty() ? stack : stack.copyWithCount(1));
            }
        }
        recognize();
    }

    /** Desenha uma receita inteira, por exemplo vinda do JEI. */
    public void draw(boolean machine, List<ItemStack> grid, List<ItemStack> outputs) {
        this.machine = machine;
        for (int i = 0; i < SAMPLES; i++) {
            List<ItemStack> from = i < PatternData.GRID ? grid : outputs;
            int index = i < PatternData.GRID ? i : i - PatternData.GRID;
            samples.setItem(i, index < from.size() ? sample(from.get(index)) : ItemStack.EMPTY);
        }
        recognize();
    }

    /** Cópia que cabe em um padrão: até uma pilha por casa, e sempre 1 na bancada. */
    public ItemStack sample(ItemStack stack) {
        return stack.isEmpty() ? ItemStack.EMPTY : LiquidItem.is(stack) && machine ? stack.copy() : stack.copyWithCount(machine ? Math.min(stack.getCount(), stack.getMaxStackSize()) : 1);
    }

    private List<ItemStack> grid() {
        return samples.getItems().subList(0, PatternData.GRID);
    }

    /** Procura a receita que usa o que está desenhado e preenche o produto. */
    public void recognize() {
        setChanged();
        int before = known;
        known = 0;
        if (!machine) {
            RecipeHolder<CraftingRecipe> holder = PatternData.recipe(level, grid());
            ItemStack result = holder == null ? ItemStack.EMPTY : holder.value().assemble(CraftingInput.of(3, 3, grid()), level.registryAccess());
            setOutput(result);
            known = result.isEmpty() ? 0 : 1;
            return;
        }
        for (RecipeHolder<ProcessingRecipe> holder : level.getRecipeManager().getAllRecipesFor(ModRegistry.PROCESSING.get())) {
            int[] slots = match(holder.value());
            if (slots != null) {
                for (int i = 0; i < slots.length; i++) {
                    samples.setItem(slots[i], samples.getItem(slots[i]).copyWithCount(holder.value().ingredients().get(i).count()));
                }
                setOutput(holder.value().result());
                known = 2 + holder.value().machine().ordinal();
                return;
            }
        }
        // Era uma receita conhecida e deixou de ser: o produto dela não vale mais.
        if (before != 0) {
            setOutput(ItemStack.EMPTY);
        }
    }

    private void setOutput(ItemStack stack) {
        samples.setItem(PatternData.GRID, stack.copy());
        samples.setItem(PatternData.GRID + 1, ItemStack.EMPTY);
        samples.setItem(PatternData.GRID + 2, ItemStack.EMPTY);
    }

    /** A casa de cada ingrediente, se o desenho tem exatamente os itens da receita. */
    private int[] match(ProcessingRecipe recipe) {
        List<SizedIngredient> ingredients = recipe.ingredients();
        long filled = grid().stream().filter(stack -> !stack.isEmpty()).count();
        if (ingredients.isEmpty() || filled != ingredients.size()) {
            return null;
        }
        int[] slots = new int[ingredients.size()];
        List<Integer> free = new ArrayList<>();
        for (int i = 0; i < PatternData.GRID; i++) {
            free.add(i);
        }
        for (int i = 0; i < slots.length; i++) {
            Integer found = null;
            for (Integer slot : free) {
                if (ingredients.get(i).ingredient().test(samples.getItem(slot))) {
                    found = slot;
                    break;
                }
            }
            if (found == null) {
                return null;
            }
            slots[i] = found;
            free.remove(found);
        }
        return slots;
    }

    public MachineType knownMachine() {
        return known < 2 ? null : MachineType.values()[known - 2];
    }

    /** Gasta um padrão vazio, daqui ou da rede, e grava. Um padrão já gravado na saída é regravado de graça. */
    public boolean engrave() {
        List<ItemStack> outputs = samples.getItems().subList(PatternData.GRID, SAMPLES).stream().filter(stack -> !stack.isEmpty()).map(ItemStack::copy).toList();
        List<ItemStack> grid = grid().stream().map(ItemStack::copy).toList();
        if (outputs.isEmpty() || grid.stream().allMatch(ItemStack::isEmpty) || !machine && known == 0) {
            return false;
        }
        if (items.getStackInSlot(RESULT).isEmpty() && !spendBlank()) {
            return false;
        }
        ItemStack pattern = new ItemStack(ModRegistry.STAR_PATTERN.get());
        pattern.set(ModRegistry.PATTERN.get(), new PatternData(machine, grid, outputs, loose));
        items.setStackInSlot(RESULT, pattern);
        return true;
    }

    private boolean spendBlank() {
        if (!items.extractItem(BLANK, 1, false).isEmpty()) {
            return true;
        }
        StorageNetwork network = network();
        return network.extract(ItemKey.of(new ItemStack(ModRegistry.BLANK_PATTERN.get())), 1, false) == 1;
    }

    @Override
    public void dropContents() {
        for (int slot = 0; slot < items.getSlots(); slot++) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), items.getStackInSlot(slot));
        }
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new EngraverMenu(id, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
        tag.put("samples", samples.write(registries));
        tag.putBoolean("machine", machine);
        tag.putInt("known", known);
        tag.putBoolean("loose", loose);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.deserializeNBT(registries, tag.getCompound("items"));
        CompoundTag drawn = tag.getCompound("samples");
        samples.read(drawn, registries);
        if (drawn.contains("Items")) {
            // Desenho salvo por uma versão antiga.
            ContainerHelper.loadAllItems(drawn, samples.getItems(), registries);
        }
        machine = tag.getBoolean("machine");
        known = tag.getInt("known");
        loose = tag.getBoolean("loose");
    }
}
