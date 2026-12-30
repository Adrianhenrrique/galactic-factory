package br.com.fabricagalactica.net;

import br.com.fabricagalactica.FabricaGalactica;
import br.com.fabricagalactica.armor.ArmorLook;
import br.com.fabricagalactica.armor.ArmorPower;
import br.com.fabricagalactica.item.StarControllerItem;
import br.com.fabricagalactica.menu.ArmorMenu;
import br.com.fabricagalactica.menu.EngraverMenu;
import br.com.fabricagalactica.menu.Samples;
import br.com.fabricagalactica.menu.TerminalMenu;
import br.com.fabricagalactica.quest.QuestPackets;
import br.com.fabricagalactica.sky.MeteorShower;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ByIdMap;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Mensagens dos terminais. Os menus do jogo só sincronizam slots, e a rede guarda bem mais do que cabe em slots. */
public final class Packets {
    private static final StreamCodec<RegistryFriendlyByteBuf, List<ItemStack>> STACKS = ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(16));

    /** Só o cliente desenha. */
    public static Consumer<ArmorFlash> flash = packet -> {};

    private Packets() {}

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(FabricaGalactica.ID, name));
    }

    /** Um item e o número que o servidor deu para ele enquanto o menu está aberto. O clique volta só com o número: o item nunca viaja de volta. */
    public record Ref(int id, ItemStack stack) {
        static final StreamCodec<RegistryFriendlyByteBuf, Ref> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Ref::id, ItemStack.OPTIONAL_STREAM_CODEC, Ref::stack, Ref::new);
    }

    /**
     * Um item da rede. Só leva a pilha na primeira vez; depois, só o número. {@code craftable}: algum padrão sabe fazer. {@code trimmed}: é
     * grande demais, e a pilha é só um resumo.
     */
    public record Line(Ref item, long count, boolean craftable, boolean trimmed) {
        static final StreamCodec<RegistryFriendlyByteBuf, Line> CODEC = StreamCodec.composite(
                Ref.CODEC, Line::item, ByteBufCodecs.VAR_LONG, Line::count, ByteBufCodecs.BOOL, Line::craftable, ByteBufCodecs.BOOL, Line::trimmed, Line::new);
    }

    /** O que mudou desde a última vez. {@code reset}: esqueça tudo antes. */
    public record View(int menu, boolean reset, List<Line> lines) implements CustomPacketPayload {
        static final Type<View> TYPE = Packets.type("view");
        static final StreamCodec<RegistryFriendlyByteBuf, View> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, View::menu, ByteBufCodecs.BOOL, View::reset, Line.CODEC.apply(ByteBufCodecs.list()), View::lines, View::new);

        @Override
        public Type<View> type() {
            return TYPE;
        }
    }

    /** Uma etapa de uma fabricação. {@code state}: CraftJob.State. */
    public record Step(ItemStack stack, long done, long total, int state) {
        static final StreamCodec<RegistryFriendlyByteBuf, Step> CODEC = StreamCodec.composite(
                ItemStack.STREAM_CODEC, Step::stack, ByteBufCodecs.VAR_LONG, Step::done, ByteBufCodecs.VAR_LONG, Step::total, ByteBufCodecs.VAR_INT, Step::state, Step::new);
    }

    /** {@code progress} de 0 a 1000. {@code eta} em segundos, -1 se não se sabe. {@code auto}: a rede pediu sozinha, para manter o estoque. {@code level}: a urgência, de -1 a 1. */
    public record Pace(int progress, int eta, boolean auto, int level) {
        static final StreamCodec<RegistryFriendlyByteBuf, Pace> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Pace::progress, ByteBufCodecs.VAR_INT, Pace::eta, ByteBufCodecs.BOOL, Pace::auto, ByteBufCodecs.VAR_INT, Pace::level, Pace::new);
    }

    public record Job(int id, Ref goal, long done, long amount, Pace pace, List<Step> steps) {
        static final StreamCodec<RegistryFriendlyByteBuf, Job> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Job::id, Ref.CODEC, Job::goal, ByteBufCodecs.VAR_LONG, Job::done, ByteBufCodecs.VAR_LONG, Job::amount,
                Pace.CODEC, Job::pace, Step.CODEC.apply(ByteBufCodecs.list()), Job::steps, Job::new);

        public ItemStack stack() {
            return goal.stack;
        }

        boolean same(Job other) {
            if (id != other.id || amount != other.amount || goal.id != other.goal.id || done != other.done || !pace.equals(other.pace) || steps.size() != other.steps.size()) {
                return false;
            }
            for (int i = 0; i < steps.size(); i++) {
                if (steps.get(i).done != other.steps.get(i).done || steps.get(i).state != other.steps.get(i).state) {
                    return false;
                }
            }
            return true;
        }
    }

    /** Quanto a rede mantém de um item, e quanto tem. */
    public record Quota(Ref item, long amount, int level, long have) {
        static final StreamCodec<RegistryFriendlyByteBuf, Quota> CODEC = StreamCodec.composite(
                Ref.CODEC, Quota::item, ByteBufCodecs.VAR_LONG, Quota::amount, ByteBufCodecs.VAR_INT, Quota::level, ByteBufCodecs.VAR_LONG, Quota::have, Quota::new);

        public ItemStack stack() {
            return item.stack;
        }

        boolean same(Quota other) {
            return item.id == other.item.id && amount == other.amount && level == other.level && have == other.have;
        }
    }

    public record Status(int menu, int state, long used, long capacity, List<Job> jobs, List<Quota> quotas) implements CustomPacketPayload {
        static final Type<Status> TYPE = Packets.type("status");
        static final StreamCodec<RegistryFriendlyByteBuf, Status> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Status::menu, ByteBufCodecs.VAR_INT, Status::state, ByteBufCodecs.VAR_LONG, Status::used,
                ByteBufCodecs.VAR_LONG, Status::capacity, Job.CODEC.apply(ByteBufCodecs.list()), Status::jobs, Quota.CODEC.apply(ByteBufCodecs.list()), Status::quotas, Status::new);

        public boolean same(Status other) {
            if (other == null || state != other.state || used != other.used || capacity != other.capacity || jobs.size() != other.jobs.size() || quotas.size() != other.quotas.size()) {
                return false;
            }
            for (int i = 0; i < jobs.size(); i++) {
                if (!jobs.get(i).same(other.jobs.get(i))) {
                    return false;
                }
            }
            for (int i = 0; i < quotas.size(); i++) {
                if (!quotas.get(i).same(other.quotas.get(i))) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public Type<Status> type() {
            return TYPE;
        }
    }

    /** Um aviso curto na tela do terminal. */
    public record Note(int menu, Component text, boolean good) implements CustomPacketPayload {
        static final Type<Note> TYPE = Packets.type("note");
        static final StreamCodec<RegistryFriendlyByteBuf, Note> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Note::menu, ComponentSerialization.STREAM_CODEC, Note::text, ByteBufCodecs.BOOL, Note::good, Note::new);

        @Override
        public Type<Note> type() {
            return TYPE;
        }
    }

    /** Uma linha da conta de um pedido: tirado do estoque, a fazer, e o que falta. */
    public record PlanLine(ItemStack stack, long used, long made, long missing) {
        static final StreamCodec<RegistryFriendlyByteBuf, PlanLine> CODEC = StreamCodec.composite(
                ItemStack.STREAM_CODEC, PlanLine::stack, ByteBufCodecs.VAR_LONG, PlanLine::used, ByteBufCodecs.VAR_LONG, PlanLine::made,
                ByteBufCodecs.VAR_LONG, PlanLine::missing, PlanLine::new);
    }

    public record Plan(int menu, ItemStack stack, long amount, boolean possible, List<PlanLine> lines, int steps) implements CustomPacketPayload {
        static final Type<Plan> TYPE = Packets.type("plan");
        static final StreamCodec<RegistryFriendlyByteBuf, Plan> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Plan::menu, ItemStack.STREAM_CODEC, Plan::stack, ByteBufCodecs.VAR_LONG, Plan::amount,
                ByteBufCodecs.BOOL, Plan::possible, PlanLine.CODEC.apply(ByteBufCodecs.list()), Plan::lines, ByteBufCodecs.VAR_INT, Plan::steps, Plan::new);

        @Override
        public Type<Plan> type() {
            return TYPE;
        }
    }

    /** Um clique do jogador no terminal. {@code item}: o número do item, ou zero. O significado de {@code amount} depende da ação. */
    public record Act(int menu, int action, int item, long amount) implements CustomPacketPayload {
        static final Type<Act> TYPE = Packets.type("act");
        static final StreamCodec<RegistryFriendlyByteBuf, Act> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Act::menu, ByteBufCodecs.VAR_INT, Act::action, ByteBufCodecs.VAR_INT, Act::item,
                ByteBufCodecs.VAR_LONG, Act::amount, Act::new);

        @Override
        public Type<Act> type() {
            return TYPE;
        }
    }

    /** O que fazer com a receita: montar uma vez, montar o máximo, ou ensinar para a rede. */
    public static final int FILL = 0;
    public static final int FILL_MOST = 1;
    public static final int TEACH = 2;

    /** Receita vinda do JEI. No Terminal de Criação, cada casa traz as opções aceitas; no Gravador, só a mostrada. */
    public record Recipe(int menu, int mode, boolean machine, List<List<ItemStack>> grid, List<ItemStack> outputs) implements CustomPacketPayload {
        static final Type<Recipe> TYPE = Packets.type("recipe");
        static final StreamCodec<RegistryFriendlyByteBuf, Recipe> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Recipe::menu, ByteBufCodecs.VAR_INT, Recipe::mode, ByteBufCodecs.BOOL, Recipe::machine, STACKS.apply(ByteBufCodecs.list(9)), Recipe::grid,
                STACKS, Recipe::outputs, Recipe::new);

        @Override
        public Type<Recipe> type() {
            return TYPE;
        }
    }

    /** O JEI soltou um item ou líquido em uma casa de amostra. */
    public record Sample(int menu, int slot, ItemStack stack) implements CustomPacketPayload {
        static final Type<Sample> TYPE = Packets.type("sample");
        static final StreamCodec<RegistryFriendlyByteBuf, Sample> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Sample::menu, ByteBufCodecs.VAR_INT, Sample::slot, ItemStack.OPTIONAL_STREAM_CODEC, Sample::stack, Sample::new);

        @Override
        public Type<Sample> type() {
            return TYPE;
        }
    }

    /** Apertou a tecla do Controle Estelar. */
    public record OpenController() implements CustomPacketPayload {
        static final Type<OpenController> TYPE = Packets.type("open_controller");
        static final StreamCodec<RegistryFriendlyByteBuf, OpenController> CODEC = StreamCodec.unit(new OpenController());

        @Override
        public Type<OpenController> type() {
            return TYPE;
        }
    }

    /** Apertou a tecla da armadura. */
    public record OpenArmor() implements CustomPacketPayload {
        static final Type<OpenArmor> TYPE = Packets.type("open_armor");
        static final StreamCodec<RegistryFriendlyByteBuf, OpenArmor> CODEC = StreamCodec.unit(new OpenArmor());

        @Override
        public Type<OpenArmor> type() {
            return TYPE;
        }
    }

    /** Mudou a aparência da armadura na tela dela. */
    public record SetLook(ArmorLook look) implements CustomPacketPayload {
        static final Type<SetLook> TYPE = Packets.type("armor_look");
        static final StreamCodec<RegistryFriendlyByteBuf, SetLook> CODEC = StreamCodec.composite(ArmorLook.STREAM_CODEC, SetLook::look, SetLook::new);

        @Override
        public Type<SetLook> type() {
            return TYPE;
        }
    }

    /** Usou um poder da armadura completa. */
    public record UseArmor(boolean burst) implements CustomPacketPayload {
        static final Type<UseArmor> TYPE = Packets.type("use_armor");
        static final StreamCodec<RegistryFriendlyByteBuf, UseArmor> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, UseArmor::burst, UseArmor::new);

        @Override
        public Type<UseArmor> type() {
            return TYPE;
        }
    }

    /** Alguém por perto usou o dash ou a explosão. */
    public record ArmorFlash(int entity, Vec3 at, Vec3 to, Kind kind) implements CustomPacketPayload {
        /** O que aconteceu. {@code to} leva o alvo, o destino, ou no x o raio ou o número da constelação. */
        public enum Kind { DASH, BURST, STAR, CATCH, REWIND, BOND, PLUNGE, SLAM, AWAKE, SLASH, FIRE_SLASH, BLINK, SIPHON, RAIN, WELL }

        private static final StreamCodec<io.netty.buffer.ByteBuf, Kind> KIND = ByteBufCodecs.idMapper(ByIdMap.continuous(Kind::ordinal, Kind.values(), ByIdMap.OutOfBoundsStrategy.ZERO), Kind::ordinal);
        private static final StreamCodec<RegistryFriendlyByteBuf, Vec3> POINT = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, Vec3::x, ByteBufCodecs.DOUBLE, Vec3::y, ByteBufCodecs.DOUBLE, Vec3::z, Vec3::new);
        static final Type<ArmorFlash> TYPE = Packets.type("armor_flash");
        static final StreamCodec<RegistryFriendlyByteBuf, ArmorFlash> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, ArmorFlash::entity, POINT, ArmorFlash::at, POINT, ArmorFlash::to, KIND, ArmorFlash::kind, ArmorFlash::new);

        @Override
        public Type<ArmorFlash> type() {
            return TYPE;
        }
    }

    /** Começou ou acabou a chuva de meteoros, para o céu mostrar. */
    public record Shower(boolean active) implements CustomPacketPayload {
        static final Type<Shower> TYPE = Packets.type("shower");
        static final StreamCodec<RegistryFriendlyByteBuf, Shower> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Shower::active, Shower::new);

        @Override
        public Type<Shower> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("6");
        QuestPackets.register(registrar);
        registrar.playToClient(Shower.TYPE, Shower.CODEC, (packet, context) -> MeteorShower.visible = packet.active);
        registrar.playToClient(View.TYPE, View.CODEC, (packet, context) -> {
            if (terminal(context.player(), packet.menu) instanceof TerminalMenu menu) {
                menu.accept(packet);
            }
        });
        registrar.playToClient(Status.TYPE, Status.CODEC, (packet, context) -> {
            if (terminal(context.player(), packet.menu) instanceof TerminalMenu menu) {
                menu.accept(packet);
            }
        });
        registrar.playToClient(Plan.TYPE, Plan.CODEC, (packet, context) -> {
            if (terminal(context.player(), packet.menu) instanceof TerminalMenu menu) {
                menu.accept(packet);
            }
        });
        registrar.playToClient(Note.TYPE, Note.CODEC, (packet, context) -> {
            if (terminal(context.player(), packet.menu) instanceof TerminalMenu menu) {
                menu.accept(packet);
            }
        });
        registrar.playToServer(OpenController.TYPE, OpenController.CODEC, (packet, context) -> {
            if (context.player() instanceof ServerPlayer player && !player.isSpectator()) {
                StarControllerItem.open(player);
            }
        });
        registrar.playToClient(ArmorFlash.TYPE, ArmorFlash.CODEC, (packet, context) -> flash.accept(packet));
        registrar.playToServer(UseArmor.TYPE, UseArmor.CODEC, (packet, context) -> {
            if (context.player() instanceof ServerPlayer player && !player.isSpectator()) {
                ArmorPower.use(player, packet.burst);
            }
        });
        registrar.playToServer(SetLook.TYPE, SetLook.CODEC, (packet, context) -> {
            if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof ArmorMenu menu && menu.stillValid(player)) {
                menu.look(packet.look);
            }
        });
        registrar.playToServer(OpenArmor.TYPE, OpenArmor.CODEC, (packet, context) -> {
            if (context.player() instanceof ServerPlayer player && !player.isSpectator()) {
                ArmorMenu.open(player);
            }
        });
        registrar.playToServer(Act.TYPE, Act.CODEC, (packet, context) -> {
            if (terminal(context.player(), packet.menu) instanceof TerminalMenu menu && menu.stillValid(context.player())) {
                menu.act(context.player(), packet);
            }
        });
        registrar.playToServer(Sample.TYPE, Sample.CODEC, (packet, context) -> {
            Player player = context.player();
            if (player.containerMenu.containerId == packet.menu && player.containerMenu.stillValid(player) && player.containerMenu instanceof Samples.Holder menu) {
                menu.sample(packet.slot, packet.stack);
            }
        });
        registrar.playToServer(Recipe.TYPE, Recipe.CODEC, (packet, context) -> {
            Player player = context.player();
            if (player.containerMenu.containerId != packet.menu || !player.containerMenu.stillValid(player)) {
                return;
            }
            if (player.containerMenu instanceof TerminalMenu menu) {
                menu.accept(player, packet);
            } else if (player.containerMenu instanceof EngraverMenu menu) {
                menu.draw(packet);
            }
        });
    }

    private static TerminalMenu terminal(Player player, int id) {
        return player.containerMenu instanceof TerminalMenu menu && menu.containerId == id ? menu : null;
    }
}
