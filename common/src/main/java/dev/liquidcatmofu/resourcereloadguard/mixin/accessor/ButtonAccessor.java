package dev.liquidcatmofu.resourcereloadguard.mixin.accessor;

import net.minecraft.client.gui.components.Button;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Button.class)
public interface ButtonAccessor {
    @Accessor("onPress") Button.OnPress resourceReloadGuard$getOnPress();
    @Accessor("onPress") @Mutable void resourceReloadGuard$setOnPress(Button.OnPress onPress);
}
