package com.huntersandgates.test;

import java.io.File;
import javax.xml.parsers.ParserConfigurationException;
import net.minecraft.ChatFormatting;
import net.minecraft.gametest.framework.GlobalTestReporter;
import net.minecraft.gametest.framework.JUnitLikeTestReporter;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.solocraft.api.AbilityCost;
import net.solocraft.api.skill.HunterAbility;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Test-only entrypoint, excluded from the production addon jar. */
@Mod(HuntersGatesTestMod.MOD_ID)
public final class HuntersGatesTestMod {
    public static final String MOD_ID = "huntersgates_test";
    public static final String CONTRACT_NAME = "Hunters Gates Native Contract";
    public static final String EXECUTIONS = MOD_ID + ":executions";
    public static final String CONTRACT_PATH = "native_contract";

    public HuntersGatesTestMod(IEventBus bus) {
        try {
            GlobalTestReporter.replaceWith(new JUnitLikeTestReporter(new File("gametest-results.xml")));
        } catch (ParserConfigurationException exception) {
            throw new IllegalStateException("Cannot initialize native GameTest XML reporter", exception);
        }
        bus.addListener(this::commonSetup);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> HunterAbilityRegistry.register(
                HunterAbility.instant(ResourceLocation.fromNamespaceAndPath(MOD_ID, CONTRACT_PATH),
                        CONTRACT_NAME, "Checks the native skill contract", "Test-only executor",
                        ChatFormatting.WHITE, AbilityCost.LOW, 40, null),
                context -> {
                    var state = context.player().getPersistentData();
                    state.putInt(EXECUTIONS, state.getInt(EXECUTIONS) + 1);
                }));
    }
}
