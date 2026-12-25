package dev.liquidcatmofu.resourcereloadguard.test;

import dev.liquidcatmofu.resourcereloadguard.ResourceReloadGuard;
import dev.liquidcatmofu.resourcereloadguard.client.MipmapReloadGuard;
import dev.liquidcatmofu.resourcereloadguard.config.ReloadGuardConfig;
import dev.liquidcatmofu.resourcereloadguard.mixin.accessor.GameSettingsAccessor;
import dev.liquidcatmofu.resourcereloadguard.policy.ReloadPolicyMode;
import dev.liquidcatmofu.resourcereloadguard.screen.ReloadGuardScreen;
import dev.liquidcatmofu.resourcereloadguard.state.ReloadGuardState;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiLanguage;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiScreenResourcePacks;
import net.minecraft.client.gui.GuiVideoSettings;
import net.minecraft.client.resources.ResourcePackListEntry;
import net.minecraft.client.resources.ResourcePackListEntryFound;
import net.minecraft.client.settings.GameSettings;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

@Mod(modid = "resource_reload_guard_client_test", name = "Resource Reload Guard Client Self-Test", version = "0.1.0", clientSideOnly = true)
public final class ClientSelfTest1122 {
    private boolean started = false;
    private int idleTicks = 0;

    @Mod.EventHandler
    public void onPreInit(FMLPreInitializationEvent event) {
        if (Boolean.getBoolean("resource_reload_guard.selfTest")) {
            ResourceReloadGuard.LOGGER.info("[ClientSelfTest] 1.12.2 Forge test mod initialized");
            MinecraftForge.EVENT_BUS.register(this);
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (started || event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        if (!(minecraft.currentScreen instanceof GuiMainMenu)) return;
        idleTicks++;
        if (idleTicks < 5) return;
        started = true;

        List<String> results = new ArrayList<>();
        Throwable failure = null;
        try {
            runAll(minecraft, results);
        } catch (Throwable t) {
            failure = t;
            ResourceReloadGuard.LOGGER.error("[ClientSelfTest] FAILED", t);
        }

        writeReport(results, failure);
        if (failure != null) {
            System.err.println("[ClientSelfTest] FAILED: " + failure);
            failure.printStackTrace(System.err);
            Runtime.getRuntime().halt(1);
        } else {
            ResourceReloadGuard.LOGGER.info("[ClientSelfTest] ALL {} CHECKS PASSED!", results.size());
            minecraft.shutdown();
        }
    }

    private static void runAll(Minecraft minecraft, List<String> results) throws Exception {
        GuiScreen mainMenu = minecraft.currentScreen;
        ReloadGuardConfig config = ResourceReloadGuard.config();
        int origDelay = config.dangerousButtonDelayTicks;
        ReloadPolicyMode origDebug = config.debugKeyPolicy;
        ReloadPolicyMode origPack = config.resourcePackPolicy;
        ReloadPolicyMode origLang = config.languagePolicy;
        ReloadPolicyMode origMipmap = config.mipmapPolicy;

        try {
            config.dangerousButtonDelayTicks = 2;
            config.debugKeyPolicy = ReloadPolicyMode.CONFIRM;
            config.resourcePackPolicy = ReloadPolicyMode.CONFIRM;
            config.languagePolicy = ReloadPolicyMode.CONFIRM;
            config.mipmapPolicy = ReloadPolicyMode.CONFIRM;

            testInitialization(minecraft);
            results.add("PASS: initialization & config");

            testDebugKeyGuard(minecraft, mainMenu);
            results.add("PASS: F3+T debug key guard, delay unlock, Esc & BLOCK policy");

            testPackSelectionGuard(minecraft, mainMenu);
            results.add("PASS: GuiScreenResourcePacks skip-unchanged, confirm, back, defer & discard");

            testLanguageSelectGuard(minecraft, mainMenu);
            results.add("PASS: GuiLanguage select-highlight, Done-button guard, back-restore, unchanged-skip & defer");

            testMipmapGuard(minecraft, mainMenu);
            results.add("PASS: GuiVideoSettings mipmap intercept, back-to-editing roundtrip, discard & defer");
        } finally {
            config.dangerousButtonDelayTicks = origDelay;
            config.debugKeyPolicy = origDebug;
            config.resourcePackPolicy = origPack;
            config.languagePolicy = origLang;
            config.mipmapPolicy = origMipmap;
            ReloadGuardState.INSTANCE.closeConfirmation();
            MipmapReloadGuard.resetTracking();
            minecraft.displayGuiScreen(mainMenu);
        }
    }

    private static void testInitialization(Minecraft minecraft) {
        check(ResourceReloadGuard.loadedModCount() > 0, "Expected loadedModCount > 0, got " + ResourceReloadGuard.loadedModCount());
        Path configFile = minecraft.gameDir.toPath().resolve("config").resolve("resource_reload_guard.toml");
        check(Files.exists(configFile), "Expected generated config file at " + configFile);
        check(!ReloadGuardState.INSTANCE.globalReloadInProgress(), "No global reload should be active on MainMenu");
    }

    private static void testDebugKeyGuard(Minecraft minecraft, GuiScreen mainMenu) throws Exception {
        Method processKeyF3 = Minecraft.class.getDeclaredMethod("processKeyF3", int.class);
        processKeyF3.setAccessible(true);

        boolean handled = (Boolean) processKeyF3.invoke(minecraft, Keyboard.KEY_T);
        check(handled, "F3+T should be intercepted and return true");
        check(minecraft.currentScreen instanceof ReloadGuardScreen, "F3+T should open ReloadGuardScreen, got " + minecraft.currentScreen);
        check(ReloadGuardState.INSTANCE.confirmationOpen(), "confirmationOpen should be true");
        check(!ReloadGuardState.INSTANCE.globalReloadInProgress(), "F3+T must not start reload before confirmation");

        ReloadGuardScreen guard = (ReloadGuardScreen) minecraft.currentScreen;
        List<GuiButton> buttons = guard.getGuardButtons();
        check(buttons.size() == 2, "Debug guard should have 2 buttons, got " + buttons.size());
        GuiButton cancelBtn = buttons.get(0);
        GuiButton reloadBtn = buttons.get(1);
        check(cancelBtn.enabled, "Cancel button must be enabled immediately");
        check(!reloadBtn.enabled, "Dangerous reload button must start disabled when delayTicks > 0");

        guard.updateScreen();
        check(!reloadBtn.enabled, "Dangerous button must remain disabled after 1 tick");
        Thread.sleep(120L);
        guard.updateScreen();
        check(reloadBtn.enabled, "Dangerous button should unlock after delayTicks & monotonic time");

        guard.closeSafely();
        check(minecraft.currentScreen == mainMenu, "Esc / closeSafely should return to MainMenu");
        check(!ReloadGuardState.INSTANCE.confirmationOpen(), "confirmationOpen should reset on close");

        ResourceReloadGuard.config().debugKeyPolicy = ReloadPolicyMode.BLOCK;
        boolean blocked = (Boolean) processKeyF3.invoke(minecraft, Keyboard.KEY_T);
        check(blocked, "Blocked F3+T should still return true");
        check(minecraft.currentScreen == mainMenu, "Blocked F3+T should stay on MainMenu");
        ResourceReloadGuard.config().debugKeyPolicy = ReloadPolicyMode.CONFIRM;
    }

    private static void testPackSelectionGuard(Minecraft minecraft, GuiScreen mainMenu) throws Exception {
        File packDir = minecraft.getResourcePackRepository().getDirResourcepacks();
        packDir.mkdirs();
        File dummyPack = new File(packDir, "detent_selftest_pack.zip");
        createDummyResourcePack(dummyPack);

        List<String> origOptionsPacks = new ArrayList<>(minecraft.gameSettings.resourcePacks);
        try {
            Method actionPerformed = GuiScreenResourcePacks.class.getDeclaredMethod("actionPerformed", GuiButton.class);
            actionPerformed.setAccessible(true);
            GuiButton doneBtn = new GuiButton(1, 0, 0, "Done");

            // 1. Unchanged selection -> closes directly without confirmation.
            GuiScreenResourcePacks unchanged = new GuiScreenResourcePacks(mainMenu);
            minecraft.displayGuiScreen(unchanged);
            unchanged.markChanged(); // Even if marked changed, empty diff must skip reload!
            actionPerformed.invoke(unchanged, doneBtn);
            check(minecraft.currentScreen == mainMenu, "Unchanged pack screen should return directly to MainMenu");
            check(!ReloadGuardState.INSTANCE.confirmationOpen(), "No confirmation for unchanged packs");

            // 2. Changed selection -> confirm -> Back -> Defer.
            GuiScreenResourcePacks editing = new GuiScreenResourcePacks(mainMenu);
            minecraft.displayGuiScreen(editing);
            ResourcePackListEntry found = findPackEntry(editing.getAvailableResourcePacks(), "detent_selftest_pack.zip");
            check(found != null, "Expected dummy test pack in availableResourcePacks");
            editing.getAvailableResourcePacks().remove(found);
            editing.getSelectedResourcePacks().add(0, found);
            editing.markChanged();

            actionPerformed.invoke(editing, doneBtn);
            check(minecraft.currentScreen instanceof ReloadGuardScreen, "Changed packs must open ReloadGuardScreen");
            ReloadGuardScreen guard = (ReloadGuardScreen) minecraft.currentScreen;
            check(guard.getGuardButtons().size() == 4, "Pack guard should have 4 buttons");
            check(!guard.getGuardButtons().get(3).enabled, "Apply now must start disabled");

            // Back to editing
            guard.triggerButton(0);
            check(minecraft.currentScreen == editing, "Back should return to GuiScreenResourcePacks");
            check(editing.getSelectedResourcePacks().contains(found), "Selection must be preserved after Back");

            // Close again -> Apply on next launch
            actionPerformed.invoke(editing, doneBtn);
            check(minecraft.currentScreen instanceof ReloadGuardScreen, "Re-closing with changes should open ReloadGuardScreen");
            ((ReloadGuardScreen) minecraft.currentScreen).triggerButton(2);
            check(minecraft.currentScreen == mainMenu, "Defer should return to MainMenu");
            check(minecraft.gameSettings.resourcePacks.contains("detent_selftest_pack.zip"),
                "Defer should persist pack name into gameSettings.resourcePacks");
            check(minecraft.getResourcePackRepository().getRepositoryEntries().isEmpty(),
                "Defer must not modify active ResourcePackRepository");

            // 3. Discard flow
            GuiScreenResourcePacks discardScreen = new GuiScreenResourcePacks(mainMenu);
            minecraft.displayGuiScreen(discardScreen);
            ResourcePackListEntry found2 = findPackEntry(discardScreen.getAvailableResourcePacks(), "detent_selftest_pack.zip");
            check(found2 != null, "Expected dummy test pack for discard flow");
            discardScreen.getAvailableResourcePacks().remove(found2);
            discardScreen.getSelectedResourcePacks().add(0, found2);
            discardScreen.markChanged();
            actionPerformed.invoke(discardScreen, doneBtn);
            check(minecraft.currentScreen instanceof ReloadGuardScreen, "Changed packs must open guard before discard");
            ((ReloadGuardScreen) minecraft.currentScreen).triggerButton(1);
            check(minecraft.currentScreen == mainMenu, "Discard should return to MainMenu");
        } finally {
            minecraft.gameSettings.resourcePacks.clear();
            minecraft.gameSettings.resourcePacks.addAll(origOptionsPacks);
            minecraft.gameSettings.saveOptions();
            dummyPack.delete();
        }
    }

    @SuppressWarnings("unchecked")
    private static void testLanguageSelectGuard(Minecraft minecraft, GuiScreen mainMenu) throws Exception {
        String origLang = minecraft.gameSettings.language;
        String origActiveCode = minecraft.getLanguageManager().getCurrentLanguage().getLanguageCode();
        try {
            Method actionPerformed = GuiLanguage.class.getDeclaredMethod("actionPerformed", GuiButton.class);
            actionPerformed.setAccessible(true);
            GuiButton doneBtn = new GuiButton(6, 0, 0, "Done");

            // 1. Clicking Done without changing language -> returns directly to MainMenu without guard.
            GuiLanguage unchangedScreen = new GuiLanguage(mainMenu, minecraft.gameSettings, minecraft.getLanguageManager());
            minecraft.displayGuiScreen(unchangedScreen);
            actionPerformed.invoke(unchangedScreen, doneBtn);
            check(minecraft.currentScreen == mainMenu, "Unchanged language Done must return directly to MainMenu");

            // 2. Clicking a language row ONLY highlights pending selection (no reload, no guard popup yet).
            GuiLanguage langScreen = new GuiLanguage(mainMenu, minecraft.gameSettings, minecraft.getLanguageManager());
            minecraft.displayGuiScreen(langScreen);

            Field listField = GuiLanguage.class.getDeclaredField("list");
            listField.setAccessible(true);
            Object listObj = listField.get(langScreen);

            Field langCodeListField = listObj.getClass().getDeclaredField("langCodeList");
            langCodeListField.setAccessible(true);
            List<String> codes = (List<String>) langCodeListField.get(listObj);

            Method elementClicked = listObj.getClass().getDeclaredMethod("elementClicked", int.class, boolean.class, int.class, int.class);
            elementClicked.setAccessible(true);
            Method isSelected = listObj.getClass().getDeclaredMethod("isSelected", int.class);
            isSelected.setAccessible(true);

            int targetIdx = -1;
            String targetCode = null;
            for (int i = 0; i < codes.size(); i++) {
                if (!codes.get(i).equals(origActiveCode)) {
                    targetIdx = i;
                    targetCode = codes.get(i);
                    if ("zh_cn".equals(targetCode)) break;
                }
            }
            check(targetIdx >= 0 && targetCode != null, "Expected another language besides " + origActiveCode);

            // Simulate GuiSlot.handleMouseInput's back-to-back double elementClicked call in one click frame
            // plus repeated Done -> Esc cycles to verify language NEVER switches without explicit confirmation.
            elementClicked.invoke(listObj, targetIdx, false, 0, 0);
            elementClicked.invoke(listObj, targetIdx, false, 0, 0);
            check(minecraft.currentScreen == langScreen, "Clicking a language item must stay on GuiLanguage (no popup until Done)");
            check((Boolean) isSelected.invoke(listObj, targetIdx), "Clicked language row must be highlighted as selected");
            check(origActiveCode.equals(minecraft.getLanguageManager().getCurrentLanguage().getLanguageCode()),
                "Clicking a language item must not reload LanguageManager");

            for (int repeat = 0; repeat < 3; repeat++) {
                actionPerformed.invoke(langScreen, doneBtn);
                check(minecraft.currentScreen instanceof ReloadGuardScreen, "Done must open ReloadGuardScreen on attempt " + repeat);
                ((ReloadGuardScreen) minecraft.currentScreen).closeSafely(); // Simulate Esc
                check(minecraft.currentScreen == langScreen, "Esc on ReloadGuardScreen must return to GuiLanguage");
                check(origActiveCode.equals(minecraft.getLanguageManager().getCurrentLanguage().getLanguageCode()),
                    "Repeated Done+Esc must never switch language");
                check(origLang.equals(minecraft.gameSettings.language),
                    "Repeated Done+Esc must never modify gameSettings.language");
            }

            // 3. Clicking Done with changed pending language -> opens ReloadGuardScreen!
            actionPerformed.invoke(langScreen, doneBtn);
            check(minecraft.currentScreen instanceof ReloadGuardScreen, "Clicking Done with changed language must open ReloadGuardScreen");
            ReloadGuardScreen guard = (ReloadGuardScreen) minecraft.currentScreen;
            check(guard.getGuardButtons().size() == 3, "Language guard should have 3 buttons");
            check(!guard.getGuardButtons().get(2).enabled, "Language Apply now must start disabled");

            // 4. Back to languages -> returns to GuiLanguage AND preserves highlighted pending language!
            guard.triggerButton(0);
            check(minecraft.currentScreen == langScreen, "Back should return to GuiLanguage");
            Object listAfterBack = listField.get(langScreen);
            check((Boolean) isSelected.invoke(listAfterBack, targetIdx), "Pending language highlight must survive Back to languages");

            // 5. Clicking Done again -> Apply on next launch!
            actionPerformed.invoke(langScreen, doneBtn);
            check(minecraft.currentScreen instanceof ReloadGuardScreen, "Second Done should open ReloadGuardScreen");
            ((ReloadGuardScreen) minecraft.currentScreen).triggerButton(1); // Apply on next launch
            check(minecraft.currentScreen == mainMenu, "Defer language should return to MainMenu");
            check(targetCode.equals(minecraft.gameSettings.language), "Defer must persist gameSettings.language");
            check(origActiveCode.equals(minecraft.getLanguageManager().getCurrentLanguage().getLanguageCode()),
                "Defer must not reload active LanguageManager");
        } finally {
            minecraft.gameSettings.language = origLang;
            minecraft.gameSettings.saveOptions();
        }
    }

    private static void testMipmapGuard(Minecraft minecraft, GuiScreen mainMenu) throws Exception {
        int origMipmap = minecraft.gameSettings.mipmapLevels;
        int changedMipmap = origMipmap == 0 ? 1 : 0;
        GameSettingsAccessor settingsAccessor = (GameSettingsAccessor) (Object) minecraft.gameSettings;

        try {
            // 1. Open GuiVideoSettings, change mipmap via GameSettings, leave -> guard opens & clears needsBlockModelRefresh.
            GuiVideoSettings video = new GuiVideoSettings(mainMenu, minecraft.gameSettings);
            minecraft.displayGuiScreen(video);
            minecraft.gameSettings.setOptionFloatValue(GameSettings.Options.MIPMAP_LEVELS, (float) changedMipmap);
            check(settingsAccessor.resourceReloadGuard$getNeedsBlockModelRefresh(), "Forge should mark needsBlockModelRefresh");

            minecraft.displayGuiScreen(mainMenu);
            check(minecraft.currentScreen instanceof ReloadGuardScreen, "Leaving GuiVideoSettings with changed mipmap must open ReloadGuardScreen");
            check(!settingsAccessor.resourceReloadGuard$getNeedsBlockModelRefresh(),
                "Mipmap guard must clear needsBlockModelRefresh before onGuiClosed");
            ReloadGuardScreen guard = (ReloadGuardScreen) minecraft.currentScreen;
            check(guard.getGuardButtons().size() == 4, "Mipmap guard should have 4 buttons");
            check(!guard.getGuardButtons().get(3).enabled, "Mipmap Apply now must start disabled");

            // 2. Back to video settings -> leaving again still triggers guard!
            guard.triggerButton(0);
            check(minecraft.currentScreen == video, "Back must return to GuiVideoSettings");
            check(minecraft.gameSettings.mipmapLevels == changedMipmap, "Back must keep selected mipmapLevels");
            minecraft.displayGuiScreen(mainMenu);
            check(minecraft.currentScreen instanceof ReloadGuardScreen, "Second exit after Back must still trigger ReloadGuardScreen");

            // 3. Discard mipmap change -> restores original level.
            ((ReloadGuardScreen) minecraft.currentScreen).triggerButton(1);
            check(minecraft.currentScreen == mainMenu, "Discard mipmap must return to MainMenu");
            check(minecraft.gameSettings.mipmapLevels == origMipmap, "Discard mipmap must restore origMipmap");

            // 4. Defer ("Apply on next launch") -> persists new mipmap without reloading.
            GuiVideoSettings video2 = new GuiVideoSettings(mainMenu, minecraft.gameSettings);
            minecraft.displayGuiScreen(video2);
            minecraft.gameSettings.setOptionFloatValue(GameSettings.Options.MIPMAP_LEVELS, (float) changedMipmap);
            minecraft.displayGuiScreen(mainMenu);
            check(minecraft.currentScreen instanceof ReloadGuardScreen, "Second GuiVideoSettings change must open guard");
            ((ReloadGuardScreen) minecraft.currentScreen).triggerButton(2);
            check(minecraft.currentScreen == mainMenu, "Defer mipmap must return to MainMenu");
            check(minecraft.gameSettings.mipmapLevels == changedMipmap, "Defer mipmap must persist new mipmapLevels");
        } finally {
            settingsAccessor.resourceReloadGuard$setNeedsBlockModelRefresh(false);
            minecraft.gameSettings.mipmapLevels = origMipmap;
            minecraft.gameSettings.saveOptions();
            MipmapReloadGuard.resetTracking();
        }
    }

    private static ResourcePackListEntry findPackEntry(List<ResourcePackListEntry> entries, String packName) {
        for (ResourcePackListEntry entry : entries) {
            if (entry instanceof ResourcePackListEntryFound
                && packName.equals(((ResourcePackListEntryFound) entry).getResourcePackEntry().getResourcePackName())) {
                return entry;
            }
        }
        return null;
    }

    private static void createDummyResourcePack(File targetZip) throws Exception {
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(targetZip))) {
            zos.putNextEntry(new ZipEntry("pack.mcmeta"));
            String mcmeta = "{\"pack\":{\"pack_format\":3,\"description\":\"SelfTest\"}}";
            zos.write(mcmeta.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void writeReport(List<String> results, Throwable failure) {
        try {
            Path out = Paths.get("client-self-test-result.txt");
            StringBuilder sb = new StringBuilder();
            sb.append(failure == null ? "STATUS: PASS\n" : "STATUS: FAIL\n");
            for (String line : results) sb.append(line).append('\n');
            if (failure != null) sb.append("ERROR: ").append(failure).append('\n');
            Files.write(out, sb.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
    }
}
