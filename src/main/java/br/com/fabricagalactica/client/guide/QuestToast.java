package br.com.fabricagalactica.client.guide;

import br.com.fabricagalactica.quest.Quest;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

/** Aviso de missão pronta. Várias de uma vez viram um aviso só, com o total. */
public final class QuestToast implements Toast {
    private static final long TIME = 5_000;

    private ItemStack icon;
    private Component name;
    private int count = 1;
    private boolean changed = true;
    private long since;

    private QuestToast(ItemStack icon, Component name) {
        this.icon = icon;
        this.name = name;
    }

    public static void show(ResourceLocation id) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        Quest quest = minecraft.level.registryAccess().registryOrThrow(Quest.KEY).get(id);
        if (quest == null) {
            return;
        }
        QuestToast there = minecraft.getToasts().getToast(QuestToast.class, NO_TOKEN);
        if (there != null) {
            there.icon = new ItemStack(quest.icon());
            there.count++;
            there.changed = true;
            return;
        }
        minecraft.getToasts().addToast(new QuestToast(new ItemStack(quest.icon()), Component.translatable(Quest.title(id))));
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 1));
    }

    @Override
    public Visibility render(GuiGraphics graphics, ToastComponent toasts, long time) {
        if (changed) {
            changed = false;
            since = time;
        }
        var font = toasts.getMinecraft().font;
        graphics.fill(0, 0, width(), height(), GuideScreen.GOLD);
        graphics.fillGradient(1, 1, width() - 1, height() - 1, 0xFF241C4C, 0xFF100B24);
        GuideScreen.stars(graphics, 2, 2, width() - 4, height() - 4, 14, 5);
        GuideScreen.diamond(graphics, 17, 16, 13, GuideScreen.CYAN);
        GuideScreen.diamond(graphics, 17, 16, 12, 0xFF1C4A5E);
        graphics.renderFakeItem(icon, 9, 8);
        graphics.drawString(font, Component.translatable(QuestScreen.KEY + "done"), 35, 7, GuideScreen.GOLD, false);
        Component line = count == 1 ? name : Component.translatable(QuestScreen.KEY + "done.many", count);
        graphics.drawString(font, font.plainSubstrByWidth(line.getString(), width() - 40), 35, 18, 0xFFFFFFFF, false);
        return time - since < TIME * toasts.getNotificationDisplayTimeMultiplier() ? Visibility.SHOW : Visibility.HIDE;
    }
}
