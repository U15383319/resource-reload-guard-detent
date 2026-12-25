package dev.liquidcatmofu.resourcereloadguard.mixin;

import dev.liquidcatmofu.resourcereloadguard.client.MipmapReloadGuard;
import dev.liquidcatmofu.resourcereloadguard.client.ReloadGuardClient;
import dev.liquidcatmofu.resourcereloadguard.state.ReloadGuardState;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Inject(method = "processKeyF3", at = @At("HEAD"), cancellable = true)
    private void resourceReloadGuard$interceptDebugReload(int auxKey, CallbackInfoReturnable<Boolean> cir) {
        if (auxKey == Keyboard.KEY_T) {
            ReloadGuardClient.requestDebugReload();
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "displayGuiScreen", at = @At("HEAD"), cancellable = true)
    private void resourceReloadGuard$guardMipmapExit(@Nullable GuiScreen target, CallbackInfo ci) {
        Minecraft minecraft = (Minecraft) (Object) this;
        if (MipmapReloadGuard.intercept(minecraft, minecraft.currentScreen, target)) {
            ci.cancel();
        }
    }

    @Inject(method = "refreshResources", at = @At("HEAD"), require = 0)
    private void resourceReloadGuard$observeStart(CallbackInfo ci) {
        ReloadGuardState.INSTANCE.beginGlobalReload();
    }

    @Inject(method = "refreshResources", at = @At("RETURN"), require = 0)
    private void resourceReloadGuard$observeEnd(CallbackInfo ci) {
        ReloadGuardState.INSTANCE.endGlobalReload();
    }
}
