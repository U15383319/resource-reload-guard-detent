package dev.liquidcatmofu.resourcereloadguard.test;

import dev.liquidcatmofu.resourcereloadguard.ResourceReloadGuard;
import dev.liquidcatmofu.resourcereloadguard.client.LanguageEntryDuck;
import dev.liquidcatmofu.resourcereloadguard.client.MipmapReloadGuard;
import dev.liquidcatmofu.resourcereloadguard.config.ReloadGuardConfig;
import dev.liquidcatmofu.resourcereloadguard.policy.ReloadPolicyMode;
import dev.liquidcatmofu.resourcereloadguard.screen.ReloadGuardScreen;
import dev.liquidcatmofu.resourcereloadguard.state.ReloadGuardState;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.screens.LanguageSelectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.VideoSettingsScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.resources.language.LanguageInfo;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import org.lwjgl.glfw.GLFW;

public final class ClientSelfTestRunner {
    private static boolean started = false;
    private static int idleTicks = 0;

    private ClientSelfTestRunner() {}

    public static void onClientTick(Minecraft minecraft) {
        if (started) return;
        if (!Boolean.getBoolean("resource_reload_guard.selfTest")) return;
        if (minecraft.getOverlay() != null) return;
        if (!(minecraft.screen instanceof TitleScreen)) return;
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
            // Non-zero exit so Gradle fails the task loudly.
            System.err.println("[ClientSelfTest] FAILED: " + failure);
            failure.printStackTrace(System.err);
            Runtime.getRuntime().halt(1);
        } else {
            ResourceReloadGuard.LOGGER.info("[ClientSelfTest] ALL {} CHECKS PASSED!", results.size());
            minecraft.stop();
        }
    }

    private static void runAll(Minecraft minecraft, List<String> results) throws Exception {
        Screen title = minecraft.screen;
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

            testDebugKeyGuard(minecraft, title);
            results.add("PASS: F3+T debug key guard, focus safety, delay unlock, Esc & BLOCK policy");

            testPackSelectionGuard(minecraft, title);
            results.add("PASS: PackSelectionScreen skip-unchanged, confirm, back, defer, discard & datapack passthrough");

            testLanguageSelectGuard(minecraft, title);
            results.add("PASS: LanguageSelectScreen skip-unchanged, confirm, back-restore & defer");

            testMipmapGuard(minecraft, title);
            results.add("PASS: VideoSettingsScreen mipmap intercept, back-to-editing roundtrip, discard & defer");
        } finally {
            config.dangerousButtonDelayTicks = origDelay;
            config.debugKeyPolicy = origDebug;
            config.resourcePackPolicy = origPack;
            config.languagePolicy = origLang;
            config.mipmapPolicy = origMipmap;
            ReloadGuardState.INSTANCE.closeConfirmation();
            MipmapReloadGuard.resetTracking();
            minecraft.setScreen(title);
        }
    }

    private static void testInitialization(Minecraft minecraft) {
        check(ResourceReloadGuard.loadedModCount() > 0, "Expected loadedModCount > 0, got " + ResourceReloadGuard.loadedModCount());
        Path configFile = minecraft.gameDirectory.toPath().resolve("config").resolve("resource_reload_guard.toml");
        check(Files.exists(configFile), "Expected generated config file at " + configFile);
        check(!ReloadGuardState.INSTANCE.globalReloadInProgress(), "No global reload should be active on TitleScreen");
    }

    private static void testDebugKeyGuard(Minecraft minecraft, Screen title) throws Exception {
        Method handleDebugKeys = KeyboardHandler.class.getDeclaredMethod("handleDebugKeys", int.class);
        handleDebugKeys.setAccessible(true);

        boolean handled = (Boolean) handleDebugKeys.invoke(minecraft.keyboardHandler, GLFW.GLFW_KEY_T);
        check(handled, "F3+T should be intercepted and return true");
        check(minecraft.screen instanceof ReloadGuardScreen, "F3+T should open ReloadGuardScreen, got " + minecraft.screen);
        check(ReloadGuardState.INSTANCE.confirmationOpen(), "confirmationOpen should be true");
        check(!ReloadGuardState.INSTANCE.globalReloadInProgress(), "F3+T must not start reload before confirmation");

        ReloadGuardScreen guard = (ReloadGuardScreen) minecraft.screen;
        List<Button> buttons = getButtons(guard);
        check(buttons.size() == 2, "Debug guard should have 2 buttons, got " + buttons.size());
        Button cancelBtn = buttons.get(0);
        Button reloadBtn = buttons.get(1);
        check(cancelBtn.active, "Cancel button must be active immediately");
        check(!reloadBtn.active, "Dangerous reload button must start disabled when delayTicks > 0");
        check(guard.getFocused() == cancelBtn, "Initial focus must be on safe Cancel button");

        // Tick 2 times + sleep 120ms to verify both tick count and monotonic time unlock.
        guard.tick();
        check(!reloadBtn.active, "Dangerous button must remain disabled after 1 tick");
        Thread.sleep(120L);
        guard.tick();
        check(reloadBtn.active, "Dangerous button should unlock after delayTicks & monotonic time");

        // Esc / onClose must safely close confirmation and return to parent.
        guard.onClose();
        check(minecraft.screen == title, "onClose should return to TitleScreen");
        check(!ReloadGuardState.INSTANCE.confirmationOpen(), "confirmationOpen should reset on close");

        // BLOCK policy must not open ReloadGuardScreen.
        ResourceReloadGuard.config().debugKeyPolicy = ReloadPolicyMode.BLOCK;
        boolean blockedHandled = (Boolean) handleDebugKeys.invoke(minecraft.keyboardHandler, GLFW.GLFW_KEY_T);
        check(blockedHandled, "Blocked F3+T should still return true");
        check(minecraft.screen == title, "Blocked F3+T should stay on TitleScreen");
        ResourceReloadGuard.config().debugKeyPolicy = ReloadPolicyMode.CONFIRM;
    }

    private static void testPackSelectionGuard(Minecraft minecraft, Screen title) throws Exception {
        PackRepository repo = minecraft.getResourcePackRepository();
        List<String> origOptionsPacks = new ArrayList<>(minecraft.options.resourcePacks);
        List<String> origRepoIds = new ArrayList<>();
        for (Pack p : repo.getSelectedPacks()) origRepoIds.add(p.getId());

        try {
            // 1. Unchanged selection -> closes directly without confirmation or reload.
            PackSelectionScreen unchanged = new PackSelectionScreen(
                title, repo, r -> { throw new AssertionError("Unchanged pack selection must not commit!"); },
                minecraft.getResourcePackDirectory(), new TextComponent("Resource Packs"));
            minecraft.setScreen(unchanged);
            unchanged.onClose();
            check(minecraft.screen == title, "Unchanged PackSelectionScreen should return directly to TitleScreen");
            check(!ReloadGuardState.INSTANCE.confirmationOpen(), "No confirmation for unchanged packs");

            // 2. Changed selection -> opens ReloadGuardScreen, test Back, Defer, Discard.
            PackSelectionScreen editing = new PackSelectionScreen(
                title, repo, r -> { throw new AssertionError("Deferred/discarded pack selection must not commit!"); },
                minecraft.getResourcePackDirectory(), new TextComponent("Resource Packs"));
            minecraft.setScreen(editing);

            PackSelectionModel model = getField(PackSelectionScreen.class, editing, "model");
            Optional<PackSelectionModel.Entry> unselectedEntry = model.getUnselected().findFirst();
            check(unselectedEntry.isPresent(), "Expected at least one unselected built-in pack (e.g. programer_art)");
            unselectedEntry.get().select();

            editing.onClose();
            check(minecraft.screen instanceof ReloadGuardScreen, "Changed packs must open ReloadGuardScreen");
            ReloadGuardScreen guard = (ReloadGuardScreen) minecraft.screen;
            List<Button> buttons = getButtons(guard);
            check(buttons.size() == 4, "Pack guard should have 4 buttons (back, discard, defer, apply), got " + buttons.size());
            check(!buttons.get(3).active, "Apply now button must start disabled");

            // Back to editing
            buttons.get(0).onPress();
            check(minecraft.screen == editing, "Back button should return to PackSelectionScreen");
            check(!ReloadGuardState.INSTANCE.confirmationOpen(), "confirmationOpen should be false after back");

            // Close again -> Apply on next launch
            editing.onClose();
            check(minecraft.screen instanceof ReloadGuardScreen, "Re-closing with changes should open ReloadGuardScreen");
            buttons = getButtons((ReloadGuardScreen) minecraft.screen);
            buttons.get(2).onPress(); // Apply on next launch
            check(minecraft.screen == title, "Defer should return to TitleScreen");
            check(!ReloadGuardState.INSTANCE.globalReloadInProgress(), "Defer must not trigger reload");
            check(minecraft.options.resourcePacks.size() > origOptionsPacks.size(),
                "Defer should persist newly selected pack to options.resourcePacks");
            List<String> afterDeferRepoIds = new ArrayList<>();
            for (Pack p : repo.getSelectedPacks()) afterDeferRepoIds.add(p.getId());
            check(afterDeferRepoIds.equals(origRepoIds), "Defer must restore active session PackRepository selection");

            // 3. Discard flow
            PackSelectionScreen discardScreen = new PackSelectionScreen(
                title, repo, r -> { throw new AssertionError("Discarded pack selection must not commit!"); },
                minecraft.getResourcePackDirectory(), new TextComponent("Resource Packs"));
            minecraft.setScreen(discardScreen);
            PackSelectionModel discardModel = getField(PackSelectionScreen.class, discardScreen, "model");
            discardModel.getUnselected().findFirst().orElseThrow(AssertionError::new).select();
            discardScreen.onClose();
            check(minecraft.screen instanceof ReloadGuardScreen, "Changed packs should open guard before discard");
            getButtons((ReloadGuardScreen) minecraft.screen).get(1).onPress(); // Discard
            check(minecraft.screen == title, "Discard should return to TitleScreen");

            // 4. Non-resource-pack PackSelectionScreen (e.g., Data Packs) must pass through untouched!
            final boolean[] committed = {false};
            PackRepository dummyDataPackRepo = new PackRepository(PackType.SERVER_DATA);
            PackSelectionScreen dataPackScreen = new PackSelectionScreen(
                title, dummyDataPackRepo, r -> committed[0] = true,
                new File(minecraft.gameDirectory, "datapacks"), new TextComponent("Data Packs"));
            minecraft.setScreen(dataPackScreen);
            dataPackScreen.onClose();
            check(committed[0], "Non-resource-pack PackSelectionScreen should commit normally without guard");
            check(minecraft.screen == title, "DataPack PackSelectionScreen should close normally");
        } finally {
            repo.setSelected(origRepoIds);
            minecraft.options.resourcePacks.clear();
            minecraft.options.resourcePacks.addAll(origOptionsPacks);
            minecraft.options.save();
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void testLanguageSelectGuard(Minecraft minecraft, Screen title) throws Exception {
        String origLang = minecraft.options.languageCode;
        LanguageInfo origSelected = minecraft.getLanguageManager().getSelected();

        try {
            // 1. Unchanged language -> Done closes directly without guard or reload.
            LanguageSelectScreen screen = new LanguageSelectScreen(title, minecraft.options, minecraft.getLanguageManager());
            minecraft.setScreen(screen);
            Button doneButton = findLanguageDoneButton(screen);
            check(doneButton != null, "LanguageSelectScreen Done button must not be null");
            doneButton.onPress();
            check(minecraft.screen == title, "Unchanged language Done should return directly to TitleScreen");
            check(!ReloadGuardState.INSTANCE.globalReloadInProgress(), "Unchanged language must not reload");

            // 2. Changed language -> opens ReloadGuardScreen, Back restores selection, Defer saves options.languageCode.
            LanguageSelectScreen editing = new LanguageSelectScreen(title, minecraft.options, minecraft.getLanguageManager());
            minecraft.setScreen(editing);
            ObjectSelectionList list = null;
            for (Object child : editing.children()) {
                if (child instanceof ObjectSelectionList) {
                    list = (ObjectSelectionList) child;
                    break;
                }
            }
            check(list != null, "Could not find LanguageSelectionList");
            Object targetEntry = null;
            String targetCode = null;
            for (Object entry : list.children()) {
                if (entry instanceof LanguageEntryDuck) {
                    String code = ((LanguageEntryDuck) entry).resourceReloadGuard$getCode();
                    if (!code.equals(origSelected.getCode())) {
                        targetEntry = entry;
                        targetCode = code;
                        if ("zh_cn".equals(code)) break;
                    }
                }
            }
            check(targetEntry != null && targetCode != null, "Expected another language entry besides " + origSelected.getCode());
            list.setSelected((ObjectSelectionList.Entry) targetEntry);

            Button editingDone = findLanguageDoneButton(editing);
            check(editingDone != null, "Editing LanguageSelectScreen Done button must not be null");
            editingDone.onPress();
            check(minecraft.screen instanceof ReloadGuardScreen, "Changed language must open ReloadGuardScreen");
            List<Button> buttons = getButtons((ReloadGuardScreen) minecraft.screen);
            check(buttons.size() == 3, "Language guard should have 3 buttons (back, defer, apply), got " + buttons.size());
            check(!buttons.get(2).active, "Language Apply now button must start disabled");

            // Back to languages -> verify pending selection restored!
            buttons.get(0).onPress();
            check(minecraft.screen == editing, "Back should return to LanguageSelectScreen");
            ObjectSelectionList restoredList = null;
            for (Object child : editing.children()) {
                if (child instanceof ObjectSelectionList) {
                    restoredList = (ObjectSelectionList) child;
                    break;
                }
            }
            check(restoredList != null && restoredList.getSelected() instanceof LanguageEntryDuck,
                "Restored language list must have selected entry");
            check(targetCode.equals(((LanguageEntryDuck) restoredList.getSelected()).resourceReloadGuard$getCode()),
                "Pending language code must be restored after Back to languages");

            // Click Done again -> Apply on next launch
            Button restoredDone = findLanguageDoneButton(editing);
            check(restoredDone != null, "Restored LanguageSelectScreen Done button must not be null");
            restoredDone.onPress();
            check(minecraft.screen instanceof ReloadGuardScreen, "Second Done should open ReloadGuardScreen");
            getButtons((ReloadGuardScreen) minecraft.screen).get(1).onPress(); // Apply on next launch
            check(minecraft.screen == title, "Deferred language should return to TitleScreen");
            check(targetCode.equals(minecraft.options.languageCode),
                "Deferred language must update options.languageCode to " + targetCode);
            check(origSelected.getCode().equals(minecraft.getLanguageManager().getSelected().getCode()),
                "Deferred language must not reload active LanguageManager");
            check(!ReloadGuardState.INSTANCE.globalReloadInProgress(), "Deferred language must not trigger reload");
        } finally {
            minecraft.options.languageCode = origLang;
            minecraft.options.save();
        }
    }

    private static void testMipmapGuard(Minecraft minecraft, Screen title) throws Exception {
        int origMipmap = minecraft.options.mipmapLevels;
        int changedMipmap = origMipmap == 0 ? 1 : 0;

        try {
            // 1. Open VideoSettingsScreen, change mipmap, leave -> guard opens.
            VideoSettingsScreen video = new VideoSettingsScreen(title, minecraft.options);
            minecraft.setScreen(video);
            minecraft.options.mipmapLevels = changedMipmap;
            minecraft.setScreen(title);

            check(minecraft.screen instanceof ReloadGuardScreen, "Leaving VideoSettingsScreen with changed mipmap must open ReloadGuardScreen");
            check(!ReloadGuardState.INSTANCE.globalReloadInProgress(), "Mipmap guard must prevent vanilla texture reload");
            List<Button> buttons = getButtons((ReloadGuardScreen) minecraft.screen);
            check(buttons.size() == 4, "Mipmap guard should have 4 buttons (back, discard, defer, apply), got " + buttons.size());
            check(!buttons.get(3).active, "Mipmap Apply now button must start disabled");

            // 2. Back to video settings -> verify mipmap restored to changed value AND leaving again STILL triggers guard!
            buttons.get(0).onPress();
            check(minecraft.screen == video, "Back to video settings must return to VideoSettingsScreen");
            check(minecraft.options.mipmapLevels == changedMipmap, "Back to video settings must keep selected mipmap level");

            minecraft.setScreen(title);
            check(minecraft.screen instanceof ReloadGuardScreen,
                "Leaving VideoSettingsScreen a second time after Back must still trigger ReloadGuardScreen");

            // 3. Discard mipmap change -> restores original level and closes to TitleScreen.
            getButtons((ReloadGuardScreen) minecraft.screen).get(1).onPress();
            check(minecraft.screen == title, "Discard mipmap should return to TitleScreen");
            check(minecraft.options.mipmapLevels == origMipmap, "Discard mipmap must restore original mipmapLevels");

            // 4. Defer ("Apply on next launch") -> persists new mipmap without reloading.
            VideoSettingsScreen video2 = new VideoSettingsScreen(title, minecraft.options);
            minecraft.setScreen(video2);
            minecraft.options.mipmapLevels = changedMipmap;
            minecraft.setScreen(title);
            check(minecraft.screen instanceof ReloadGuardScreen, "Second VideoSettingsScreen change must open guard");
            getButtons((ReloadGuardScreen) minecraft.screen).get(2).onPress(); // Apply on next launch
            check(minecraft.screen == title, "Defer mipmap should return to TitleScreen");
            check(minecraft.options.mipmapLevels == changedMipmap, "Defer mipmap must persist new mipmapLevels");
            check(!ReloadGuardState.INSTANCE.globalReloadInProgress(), "Defer mipmap must not trigger reload");
        } finally {
            minecraft.options.mipmapLevels = origMipmap;
            minecraft.options.save();
            MipmapReloadGuard.resetTracking();
        }
    }

    private static Button findLanguageDoneButton(Screen screen) {
        Button fallback = null;
        for (Object child : screen.children()) {
            if (child instanceof Button) {
                Button candidate = (Button) child;
                if (CommonComponents.GUI_DONE.equals(candidate.getMessage())) {
                    return candidate;
                }
                fallback = candidate;
            }
        }
        return fallback;
    }

    private static List<Button> getButtons(Screen screen) {
        List<Button> buttons = new ArrayList<>();
        for (Object child : screen.children()) {
            if (child instanceof Button) buttons.add((Button) child);
        }
        return buttons;
    }

    @SuppressWarnings("unchecked")
    private static <T> T getField(Class<?> owner, Object instance, String name) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return (T) field.get(instance);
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
