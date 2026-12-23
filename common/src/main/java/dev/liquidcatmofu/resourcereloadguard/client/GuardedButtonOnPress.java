package dev.liquidcatmofu.resourcereloadguard.client;

import java.util.function.BiConsumer;
import net.minecraft.client.gui.components.Button;

public final class GuardedButtonOnPress implements Button.OnPress {
    private final Button.OnPress delegate;
    private final BiConsumer<Button, Button.OnPress> handler;

    public GuardedButtonOnPress(Button.OnPress delegate, BiConsumer<Button, Button.OnPress> handler) {
        this.delegate = delegate;
        this.handler = handler;
    }

    @Override
    public void onPress(Button button) {
        handler.accept(button, delegate);
    }
}
