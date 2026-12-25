package dev.liquidcatmofu.resourcereloadguard.mixin;

import dev.liquidcatmofu.resourcereloadguard.client.GuiLanguageDuck;
import dev.liquidcatmofu.resourcereloadguard.client.GuiLanguageListDuck;
import dev.liquidcatmofu.resourcereloadguard.state.ReloadGuardState;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiLanguage;
import net.minecraft.client.resources.Language;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.client.gui.GuiLanguage$List")
abstract class GuiLanguageListMixin implements GuiLanguageListDuck {
    @Shadow @Final private List<String> langCodeList;
    @Shadow @Final private Map<String, Language> languageMap;
    @Shadow protected abstract void elementClicked(int slotIndex, boolean isDoubleClick, int mouseX, int mouseY);

    @Unique private GuiLanguage resourceReloadGuard$owner;

    @Override
    public Language resourceReloadGuard$getLanguage(String code) {
        return this.languageMap.get(code);
    }

    @Override
    public void resourceReloadGuard$applyLanguageCode(String code) {
        int index = this.langCodeList.indexOf(code);
        if (index >= 0) {
            this.elementClicked(index, false, 0, 0);
        }
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void resourceReloadGuard$attachToScreen(GuiLanguage outer, Minecraft mcIn, CallbackInfo ci) {
        this.resourceReloadGuard$owner = outer;
        if (outer != null) {
            ((GuiLanguageDuck) outer).resourceReloadGuard$attachList(this);
        }
    }

    @Inject(method = "elementClicked", at = @At("HEAD"), cancellable = true)
    private void resourceReloadGuard$selectPendingOnly(int slotIndex, boolean isDoubleClick, int mouseX, int mouseY, CallbackInfo ci) {
        if (ReloadGuardState.INSTANCE.bypass()) return;

        // Always cancel non-bypassed clicks (note vanilla GuiSlot.handleMouseInput invokes
        // elementClicked twice in a single click frame) so vanilla never reloads behind our back.
        if (this.resourceReloadGuard$owner != null && slotIndex >= 0 && slotIndex < this.langCodeList.size()) {
            GuiLanguageDuck duck = (GuiLanguageDuck) this.resourceReloadGuard$owner;
            duck.resourceReloadGuard$attachList(this);
            duck.resourceReloadGuard$setPendingLanguageCode(this.langCodeList.get(slotIndex));
        }
        ci.cancel();
    }

    @Inject(method = "isSelected", at = @At("HEAD"), cancellable = true)
    private void resourceReloadGuard$highlightPending(int slotIndex, CallbackInfoReturnable<Boolean> cir) {
        if (this.resourceReloadGuard$owner == null || slotIndex < 0 || slotIndex >= this.langCodeList.size()) return;

        String pending = ((GuiLanguageDuck) this.resourceReloadGuard$owner).resourceReloadGuard$getPendingLanguageCode();
        if (pending != null) {
            cir.setReturnValue(this.langCodeList.get(slotIndex).equals(pending));
        }
    }
}
