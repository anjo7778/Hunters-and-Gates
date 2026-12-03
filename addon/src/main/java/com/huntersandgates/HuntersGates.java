package com.huntersandgates;

import com.huntersandgates.command.PowerCommands;
import com.huntersandgates.entity.PowerEntities;
import com.huntersandgates.integration.EpicFightGuardBridge;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerProfiles;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;

/** The first-party hunter abilities addon; SLR remains the progression owner. */
@Mod(HuntersGates.ID)
public final class HuntersGates {
    public static final String ID = "huntersgates";

    public HuntersGates(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER,
                com.huntersandgates.currency.WorldCurrencyConfig.SPEC, com.huntersandgates.currency.WorldCurrencyConfig.FILE);
        PowerProfiles.ATTACHMENTS.register(modBus);
        com.huntersandgates.food.FoodItems.ITEMS.register(modBus);
        com.huntersandgates.food.FoodStaples.BLOCKS.register(modBus);
        com.huntersandgates.food.FoodStaples.ITEMS.register(modBus);
        modBus.addListener(com.huntersandgates.food.FoodNetwork::register);
        com.huntersandgates.phone.PhoneItems.ITEMS.register(modBus);
        com.huntersandgates.phone.PhoneProfiles.ATTACHMENTS.register(modBus);
        NeoForge.EVENT_BUS.register(com.huntersandgates.phone.PhoneProfiles.class);
        modBus.addListener(com.huntersandgates.phone.PhoneNetwork::register);
        PowerEntities.TYPES.register(modBus);
        com.huntersandgates.monster.MonsterEntities.TYPES.register(modBus);
        com.huntersandgates.entity.PowerSounds.SOUNDS.register(modBus);
        modBus.addListener(this::commonSetup);
        com.huntersandgates.worldgen.lostcities.LostCitiesIntegration.init(modBus);
        modBus.addListener(com.huntersandgates.policy.network.PowerPolicyNetwork::register);
        modBus.addListener(com.huntersandgates.country.network.CountryNetwork::register);
        modBus.addListener(com.huntersandgates.society.network.SocietyNetwork::register);
        modBus.addListener(com.huntersandgates.tournament.network.TournamentNetwork::register);
        modBus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent event)->event.put(PowerEntities.DECOY.get(),com.huntersandgates.entity.PowerDecoyEntity.attributes().build()));
        NeoForge.EVENT_BUS.register(PowerProfiles.class);
        NeoForge.EVENT_BUS.register(PowerCombat.class);
        NeoForge.EVENT_BUS.register(PowerCommands.class);
        if (ModList.get().isLoaded("hunter_society")) {
            NeoForge.EVENT_BUS.register(com.huntersandgates.command.GateCommands.class);
        }
        NeoForge.EVENT_BUS.register(com.huntersandgates.platform.PowerRuntime.class);
        NeoForge.EVENT_BUS.register(com.huntersandgates.platform.NpcPowerProfiles.class);
        NeoForge.EVENT_BUS.register(com.huntersandgates.policy.PowerPolicyServer.class);
        NeoForge.EVENT_BUS.register(com.huntersandgates.platform.PowerOperations.class);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            PowerAbilities.register();
            if (ModList.get().isLoaded("epicfight")) {
                EpicFightGuardBridge.register();
            }
        });
    }
}
