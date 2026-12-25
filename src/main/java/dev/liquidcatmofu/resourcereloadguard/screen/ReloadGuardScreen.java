package dev.liquidcatmofu.resourcereloadguard.screen;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Keyboard;

public final class ReloadGuardScreen extends GuiScreen {
    public static final class Action {
        private final String label;
        private final Runnable callback;
        private final boolean dangerous;

        public Action(String label, Runnable callback, boolean dangerous) {
            this.label = label;
            this.callback = callback;
            this.dangerous = dangerous;
        }

        public String label() { return label; }
        public Runnable callback() { return callback; }
        public boolean dangerous() { return dangerous; }
    }

    private final String title;
    private final GuiScreen returnScreen;
    private final List<String> lines;
    private final List<Action> actions;
    private final int delayTicks;
    private final Runnable closeCallback;
    private final List<GuiButton> dangerousButtons = new ArrayList<>();
    private List<String> configHintLines = Collections.emptyList();
    private int ticks;
    private long openedAtNanos;

    public ReloadGuardScreen(String title, GuiScreen returnScreen, List<String> lines, List<Action> actions,
                             int delayTicks, Runnable closeCallback) {
        this.title = title;
        this.returnScreen = returnScreen;
        this.lines = Collections.unmodifiableList(new ArrayList<>(lines));
        this.actions = Collections.unmodifiableList(new ArrayList<>(actions));
        this.delayTicks = Math.max(0, delayTicks);
        this.closeCallback = closeCallback;
    }

    @Override
    public void initGui() {
        this.buttonList.clear();
        this.dangerousButtons.clear();
        this.ticks = 0;
        this.openedAtNanos = System.nanoTime();
        String hintText = I18n.format("resource_reload_guard.screen.config_hint");
        this.configHintLines = this.fontRenderer.listFormattedStringToWidth(hintText, Math.max(100, this.width - 20));
        int configHintHeight = this.configHintLines.size() * 10;
        int buttonWidth = Math.min(240, Math.max(120, this.width - 40));
        int startY = Math.max(32, Math.min(this.height - 36 - configHintHeight - this.actions.size() * 24, 92 + this.lines.size() * 12));
        for (int i = 0; i < this.actions.size(); i++) {
            Action action = this.actions.get(i);
            GuiButton button = new GuiButton(i, (this.width - buttonWidth) / 2, startY + i * 24, buttonWidth, 20, action.label());
            if (action.dangerous()) {
                button.enabled = this.delayTicks == 0;
                this.dangerousButtons.add(button);
            }
            this.addButton(button);
        }
    }

    @Override
    public void updateScreen() {
        this.ticks++;
        long minimumDelayNanos = this.delayTicks * 50_000_000L;
        if (this.ticks >= this.delayTicks && System.nanoTime() - this.openedAtNanos >= minimumDelayNanos) {
            for (GuiButton button : this.dangerousButtons) {
                button.enabled = true;
            }
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (!button.enabled) return;
        if (button.id >= 0 && button.id < this.actions.size()) {
            this.actions.get(button.id).callback().run();
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            closeSafely();
        }
    }

    public void closeSafely() {
        this.closeCallback.run();
        if (this.mc != null) {
            this.mc.displayGuiScreen(this.returnScreen);
        }
    }

    public List<GuiButton> getGuardButtons() {
        return Collections.unmodifiableList(this.buttonList);
    }

    public void triggerButton(int index) throws IOException {
        if (index >= 0 && index < this.buttonList.size()) {
            actionPerformed(this.buttonList.get(index));
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.drawDefaultBackground();
        this.drawCenteredString(this.fontRenderer, this.title, this.width / 2, 24, 0xFFFFFF);
        int y = 48;
        for (String line : this.lines) {
            this.drawCenteredString(this.fontRenderer, line, this.width / 2, y, 0xA0A0A0);
            y += 12;
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
        int hintY = this.height - 10 - this.configHintLines.size() * 10;
        for (String hintLine : this.configHintLines) {
            this.drawCenteredString(this.fontRenderer, hintLine, this.width / 2, hintY, 0x808080);
            hintY += 10;
        }
    }
}
