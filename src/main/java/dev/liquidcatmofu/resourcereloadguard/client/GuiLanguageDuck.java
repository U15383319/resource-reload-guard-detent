package dev.liquidcatmofu.resourcereloadguard.client;

public interface GuiLanguageDuck {
    String resourceReloadGuard$getPendingLanguageCode();
    void resourceReloadGuard$setPendingLanguageCode(String code);
    void resourceReloadGuard$attachList(GuiLanguageListDuck listDuck);
}
