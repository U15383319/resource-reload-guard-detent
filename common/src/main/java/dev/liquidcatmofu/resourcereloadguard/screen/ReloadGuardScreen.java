package dev.liquidcatmofu.resourcereloadguard.screen;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.util.FormattedCharSequence;

public final class ReloadGuardScreen extends Screen {
    public static final class Action {
        private final Component label;
        private final Runnable callback;
        private final boolean dangerous;

        public Action(Component label, Runnable callback, boolean dangerous) {
            this.label = label;
            this.callback = callback;
            this.dangerous = dangerous;
        }

        public Component label() { return label; }
        public Runnable callback() { return callback; }
        public boolean dangerous() { return dangerous; }
    }

    private final Screen returnScreen;
    private final List<Component> lines;
    private final List<Action> actions;
    private final int delayTicks;
    private final Runnable closeCallback;
    private final List<Button> dangerousButtons = new ArrayList<>();
    private List<FormattedCharSequence> configHintLines = Collections.emptyList();
    private int ticks;
    private long openedAtNanos;

    public ReloadGuardScreen(Component title, Screen returnScreen, List<Component> lines, List<Action> actions,
                             int delayTicks, Runnable closeCallback) {
        super(title);
        this.returnScreen = returnScreen;
        this.lines = Collections.unmodifiableList(new ArrayList<>(lines));
        this.actions = Collections.unmodifiableList(new ArrayList<>(actions));
        this.delayTicks = Math.max(0, delayTicks);
        this.closeCallback = closeCallback;
    }

    @Override
    protected void init() {
        dangerousButtons.clear();
        ticks = 0;
        openedAtNanos = System.nanoTime();
        configHintLines = font.split(new TranslatableComponent("resource_reload_guard.screen.config_hint"), Math.max(100, width - 20));
        int configHintHeight = configHintLines.size() * 10;
        int buttonWidth = Math.min(240, Math.max(120, width - 40));
        int startY = Math.max(32, Math.min(height - 36 - configHintHeight - actions.size() * 24, 92 + lines.size() * 12));
        Button safeFocus = null;
        for (int i = 0; i < actions.size(); i++) {
            final Action action = actions.get(i);
            Button button = new Button((width - buttonWidth) / 2, startY + i * 24, buttonWidth, 20,
                action.label(), ignored -> action.callback().run());
            if (action.dangerous()) {
                button.active = delayTicks == 0;
                dangerousButtons.add(button);
            } else if (safeFocus == null) {
                safeFocus = button;
            }
            addButton(button);
        }
        if (safeFocus != null) {
            setFocused(safeFocus);
            safeFocus.changeFocus(true);
        }
    }

    @Override
    public void tick() {
        ticks++;
        long minimumDelayNanos = delayTicks * 50_000_000L;
        if (ticks >= delayTicks && System.nanoTime() - openedAtNanos >= minimumDelayNanos) {
            for (Button button : dangerousButtons) {
                button.active = true;
            }
        }
    }

    @Override
    public void render(PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
        renderBackground(poseStack);
        drawCenteredString(poseStack, font, title, width / 2, 24, 0xFFFFFF);
        int y = 48;
        for (Component line : lines) {
            drawCenteredString(poseStack, font, line, width / 2, y, 0xA0A0A0);
            y += 12;
        }
        super.render(poseStack, mouseX, mouseY, partialTick);
        int hintY = height - 10 - configHintLines.size() * 10;
        for (FormattedCharSequence hintLine : configHintLines) {
            font.drawShadow(poseStack, hintLine, (width - font.width(hintLine)) / 2.0f, hintY, 0x808080);
            hintY += 10;
        }
    }

    @Override
    public void onClose() {
        closeCallback.run();
        if (minecraft != null) {
            minecraft.setScreen(returnScreen);
        }
    }

    @Override
    public String getNarrationMessage() {
        return new TextComponent("").append(title).append(". ")
            .append(new TranslatableComponent("resource_reload_guard.screen.narration")).append(". ")
            .append(new TranslatableComponent("resource_reload_guard.screen.config_hint")).getString();
    }
}
