package br.com.fabricagalactica.storage;

import br.com.fabricagalactica.item.LiquidItem;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.slf4j.Logger;

/** Um tipo de item com os seus componentes, sem quantidade. Serve de chave em mapas. */
public final class ItemKey {
    public static final Codec<ItemKey> CODEC = ItemStack.SINGLE_ITEM_CODEC.xmap(ItemKey::of, key -> key.stack);
    private static final Logger LOG = LogUtils.getLogger();
    /** Acima disto o cliente recebe só o resumo do item. O item de verdade continua inteiro no servidor. */
    private static final int MOST_BYTES = 64 * 1024;
    /** O que sobra no resumo de um item grande demais: o bastante para reconhecer. */
    private static final DataComponentType<?>[] SUMMARY = {DataComponents.DAMAGE, DataComponents.MAX_DAMAGE, DataComponents.RARITY,
            DataComponents.CUSTOM_MODEL_DATA, DataComponents.DYED_COLOR, DataComponents.BASE_COLOR, DataComponents.ENCHANTMENTS, DataComponents.CUSTOM_NAME, DataComponents.ITEM_NAME};
    /**
     * Componentes de outros mods que não sabem se comparar: duas leituras dos mesmos dados saem diferentes, e o item entraria na rede para
     * nunca mais ser achado. Cada tipo é conferido na primeira vez que aparece.
     */
    private static final Map<DataComponentType<?>, Boolean> FRAGILE = new ConcurrentHashMap<>();

    private static final Set<Item> REFUSED = ConcurrentHashMap.newKeySet();

    /** Como mandar o item para um cliente. {@code trimmed}: é só o resumo. */
    public record Face(ItemStack stack, boolean trimmed, int bytes) {}

    private final ItemStack stack;
    /** Os dados salvos, quando a comparação do jogo não serve para este item. */
    private final Tag exact;
    private final int hash;
    private Optional<Tag> tag;
    private Face face;

    private ItemKey(ItemStack stack) {
        this.stack = stack;
        this.exact = fragile(stack) ? encode(stack, registries()).orElse(null) : null;
        this.hash = exact == null ? ItemStack.hashItemAndComponents(stack) : 31 * stack.getItem().hashCode() + exact.hashCode();
    }

    public static ItemKey of(ItemStack stack) {
        return new ItemKey(stack.copyWithCount(1));
    }

    /** A chave de um líquido: cada unidade vale 1 mB. */
    public static ItemKey of(FluidStack fluid) {
        return new ItemKey(LiquidItem.units(fluid, 1));
    }

    public boolean liquid() {
        return LiquidItem.is(stack);
    }

    public FluidStack fluid(long amount) {
        return LiquidItem.fluid(stack).copyWithAmount((int) Math.min(amount, Integer.MAX_VALUE));
    }

    /** O que junta as versões de uma coisa só: o item, sejam quais forem os dados. Cada líquido é um tipo. */
    Object kind() {
        return liquid() ? this : stack.getItem();
    }

    /** Quanto isto ocupa em um cristal: um balde de líquido pesa como um item. */
    long weight(long count) {
        return liquid() ? Math.ceilDiv(count, 1000) : count;
    }

    private static RegistryAccess registries() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server == null ? null : server.registryAccess();
    }

    private static boolean fragile(ItemStack stack) {
        if (stack.isComponentsPatchEmpty()) {
            return false;
        }
        for (Map.Entry<DataComponentType<?>, Optional<?>> entry : stack.getComponentsPatch().entrySet()) {
            Boolean known = FRAGILE.get(entry.getKey());
            if (known == null && entry.getValue().isPresent()) {
                known = test(entry.getKey(), entry.getValue().get());
            }
            if (Boolean.TRUE.equals(known)) {
                return true;
            }
        }
        return false;
    }

    /** Salva e lê de volta: tem de sair igual. Nulo se não dá para saber agora. */
    @SuppressWarnings("unchecked")
    private static <T> Boolean test(DataComponentType<T> type, Object value) {
        RegistryAccess registries = registries();
        Codec<T> codec = type.codec();
        if (registries == null || codec == null) {
            return null;
        }
        boolean broken;
        try {
            var ops = registries.createSerializationContext(NbtOps.INSTANCE);
            Optional<Tag> saved = codec.encodeStart(ops, (T) value).result();
            Optional<T> again = saved.flatMap(data -> codec.parse(ops, data).result());
            if (again.isEmpty()) {
                return null;
            }
            broken = !again.get().equals(value) || again.get().hashCode() != value.hashCode();
        } catch (RuntimeException e) {
            return null;
        }
        if (broken) {
            LOG.info("Data component {} does not compare by content; items with it will be compared by their saved data", type);
        }
        FRAGILE.put(type, broken);
        return broken;
    }

    private static Optional<Tag> encode(ItemStack stack, HolderLookup.Provider registries) {
        if (registries == null) {
            return Optional.empty();
        }
        try {
            return ItemStack.SINGLE_ITEM_CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), stack)
                    .ifError(error -> refuse(stack, error.message())).result();
        } catch (RuntimeException e) {
            refuse(stack, String.valueOf(e));
            return Optional.empty();
        }
    }

    /** Avisa uma vez por item: um funil insistindo encheria o registro do servidor. */
    private static void refuse(ItemStack stack, String why) {
        if (REFUSED.add(stack.getItem())) {
            LOG.warn("Some {} have data that cannot be saved, so they will not be stored: {}", stack.getItem(), why);
        }
    }

    /** O item salvo. Guardado aqui, porque os dados de uma chave nunca mudam e o mundo é salvo muitas vezes. */
    private Optional<Tag> tag(HolderLookup.Provider registries) {
        if (tag == null) {
            Optional<Tag> made = exact != null ? Optional.of(exact) : encode(stack, registries);
            if (stack.isComponentsPatchEmpty()) {
                return made;
            }
            tag = made;
        }
        return tag;
    }

    /** Dá para salvar com o mundo? Se não der, guardar seria perder. */
    boolean storable(HolderLookup.Provider registries) {
        return stack.isComponentsPatchEmpty() || tag(registries).isPresent();
    }

    /** O item do jeito que vai para o cliente: inteiro, ou só o resumo se for grande demais ou se o mod dele não souber mandar. */
    public Face face(RegistryAccess registries) {
        if (face == null) {
            face = stack.isComponentsPatchEmpty() ? new Face(stack, false, 8) : draw(registries);
        }
        return face;
    }

    private Face draw(RegistryAccess registries) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries, ConnectionType.NEOFORGE);
        try {
            ItemStack.STREAM_CODEC.encode(buf, stack);
            if (buf.readableBytes() <= MOST_BYTES) {
                return new Face(stack, false, buf.readableBytes());
            }
        } catch (RuntimeException e) {
            LOG.warn("Item {} cannot be sent to clients, showing a summary", stack.getItem(), e);
        } finally {
            buf.release();
        }
        ItemStack summary = new ItemStack(stack.getItem());
        for (DataComponentType<?> type : SUMMARY) {
            copy(type, summary);
        }
        return new Face(summary, true, 256);
    }

    private <T> void copy(DataComponentType<T> type, ItemStack to) {
        T value = stack.get(type);
        if (value != null && !value.equals(to.get(type))) {
            to.set(type, value);
        }
    }

    /** Só para ler: quem mudar esta pilha quebra os mapas. */
    public ItemStack stack() {
        return stack;
    }

    /** Alguém pôs um nome ou guardou coisas dentro: a rede nunca gasta por conta própria no lugar de outro. */
    boolean precious() {
        return stack.has(DataComponents.CUSTOM_NAME) || !stack.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY).isEmpty()
                || stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyStream().findAny().isPresent();
    }

    /** Seria a mesma chave, sem precisar criar uma. */
    boolean is(ItemStack other) {
        return exact == null ? ItemStack.isSameItemSameComponents(stack, other) : stack.is(other.getItem()) && equals(of(other));
    }

    public ItemStack toStack(long count) {
        return stack.copyWithCount((int) Math.min(count, Integer.MAX_VALUE));
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof ItemKey key && key.hash == hash
                && (exact == null ? ItemStack.isSameItemSameComponents(stack, key.stack) : stack.is(key.stack.getItem()) && exact.equals(key.exact));
    }

    @Override
    public int hashCode() {
        return hash;
    }

    static ListTag save(Object2LongMap<ItemKey> items, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Object2LongMap.Entry<ItemKey> entry : items.object2LongEntrySet()) {
            entry.getKey().tag(registries).ifPresent(item -> {
                CompoundTag tag = new CompoundTag();
                tag.put("item", item);
                tag.putLong("count", entry.getLongValue());
                list.add(tag);
            });
        }
        return list;
    }

    /** O que não der para ler, por exemplo de um mod que saiu, vai para {@code unknown} do jeito que estava. */
    static Object2LongOpenHashMap<ItemKey> load(ListTag list, HolderLookup.Provider registries, ListTag unknown) {
        Object2LongOpenHashMap<ItemKey> items = new Object2LongOpenHashMap<>();
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        for (Tag entry : list) {
            CompoundTag tag = (CompoundTag) entry;
            CODEC.parse(ops, tag.get("item")).result().ifPresentOrElse(key -> items.addTo(key, tag.getLong("count")), () -> unknown.add(tag));
        }
        return items;
    }
}
