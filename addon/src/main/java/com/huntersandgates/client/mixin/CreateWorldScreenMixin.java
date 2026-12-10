package com.huntersandgates.client.mixin;

import com.huntersandgates.client.settings.PowerCreationTab;
import com.huntersandgates.client.settings.PowerSettingsClient;
import java.util.Arrays;
import java.util.Optional;
import net.minecraft.client.gui.components.tabs.Tab;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CreateWorldScreen.class)
public abstract class CreateWorldScreenMixin {
    @Inject(method = "init", at = @At("HEAD"))
    private void huntersgates$defaultAwakeningWorldSetup(CallbackInfo callback) {
        com.huntersandgates.client.settings.CountryClient.prepareCreationDefaults((CreateWorldScreen)(Object)this);
    }

    @Inject(method = "onCreate", at = @At("HEAD"), cancellable = true)
    private void huntersgates$checkAwakeningWorldSetup(CallbackInfo callback) {
        if(!com.huntersandgates.client.settings.CountryClient.readyToCreate((CreateWorldScreen)(Object)this))callback.cancel();
    }

    @ModifyArg(method = "init", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/gui/components/tabs/TabNavigationBar$Builder;addTabs([Lnet/minecraft/client/gui/components/tabs/Tab;)Lnet/minecraft/client/gui/components/tabs/TabNavigationBar$Builder;"), index = 0)
    private Tab[] huntersgates$creationTab(Tab[] original) {
        Tab[] tabs = Arrays.copyOf(original, original.length + 1);
        tabs[original.length] = new PowerCreationTab((CreateWorldScreen) (Object) this);
        return tabs;
    }

    @Inject(method = "createNewWorldDirectory", at = @At("RETURN"))
    private void huntersgates$stageConfirmedWorld(CallbackInfoReturnable<Optional<LevelStorageSource.LevelStorageAccess>> callback) {
        callback.getReturnValue().ifPresent(access ->
                PowerSettingsClient.stageCreation((CreateWorldScreen) (Object) this, access));
    }

    @Inject(method = "popScreen", at = @At("HEAD"))
    private void huntersgates$cancelDraft(CallbackInfo callback) {
        PowerSettingsClient.cancelCreation((CreateWorldScreen) (Object) this);
    }
}
