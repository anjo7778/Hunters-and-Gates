package com.huntersandgates;
import com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity;
import com.huntersandgates.families.fire.PowerFieldEntity;

import com.huntersandgates.appearance.AppearanceCommands;
import com.huntersandgates.appearance.AppearanceProfiles;
import com.huntersandgates.appearance.AppearanceNetwork;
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
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON,
                com.huntersandgates.release.Alpha1Profile.SPEC, com.huntersandgates.release.Alpha1Profile.FILE);
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER,
                com.huntersandgates.currency.WorldCurrencyConfig.SPEC, com.huntersandgates.currency.WorldCurrencyConfig.FILE);
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER,
                com.huntersandgates.progression.NativeStatProjectionConfig.SPEC,
                com.huntersandgates.progression.NativeStatProjectionConfig.FILE);
        modBus.addListener(com.huntersandgates.progression.SharedProgressionWorldPolicy::register);
        com.huntersandgates.platform.extensions.FamilyModules.bootstrap(modBus);
        com.huntersandgates.monarch.MonarchVessels.register();
        com.huntersandgates.destruction.DestructionBlocks.BLOCKS.register(modBus);
        modBus.addListener(com.huntersandgates.destruction.DestructionNetwork::register);
        modBus.addListener(com.huntersandgates.integration.IntegrationDiagnosticsNetwork::register);
        PowerProfiles.ATTACHMENTS.register(modBus);
        com.huntersandgates.endgame.PrivateSystemVault.ATTACHMENTS.register(modBus);
        com.huntersandgates.endgame.PrivateSystemObjectives.ATTACHMENTS.register(modBus);
        com.huntersandgates.endgame.PrivateSanctuary.ATTACHMENTS.register(modBus);
        com.huntersandgates.endgame.SanctuaryFacilities.ATTACHMENTS.register(modBus);
        com.huntersandgates.food.FoodItems.ITEMS.register(modBus);
        com.huntersandgates.food.FoodStaples.BLOCKS.register(modBus);
        com.huntersandgates.food.FoodStaples.ITEMS.register(modBus);
        modBus.addListener(com.huntersandgates.food.FoodNetwork::register);
        modBus.addListener(com.huntersandgates.currency.WorldCurrencyNetwork::register);
        AppearanceProfiles.ATTACHMENTS.register(modBus);
        com.huntersandgates.phone.PhoneItems.ITEMS.register(modBus);
        com.huntersandgates.phone.PhoneProfiles.ATTACHMENTS.register(modBus);
        NeoForge.EVENT_BUS.register(com.huntersandgates.phone.PhoneProfiles.class);
        modBus.addListener(com.huntersandgates.phone.PhoneNetwork::register);
        com.huntersandgates.navigation.GateNavigationService.ATTACHMENTS.register(modBus);
        modBus.addListener(com.huntersandgates.navigation.GateNavigationNetwork::register);
        com.huntersandgates.city.infrastructure.InfrastructureServer.ATTACHMENTS.register(modBus);
        com.huntersandgates.city.infrastructure.ModernTerrainBaseline.ATTACHMENTS.register(modBus);
        com.huntersandgates.transport.roads.RoadConstructionServer.ATTACHMENTS.register(modBus);
        if (ModList.get().isLoaded("mtr")) com.huntersandgates.transport.service.RailInfrastructureServer.ATTACHMENTS.register(modBus);
        PowerEntities.TYPES.register(modBus);
        com.huntersandgates.equipment.EquipmentContent.register(modBus);
        com.huntersandgates.equipment.BattleAxeContent.register(modBus);
        com.huntersandgates.equipment.PolearmContent.register(modBus);
        com.huntersandgates.equipment.KatanaContent.register(modBus);
        com.huntersandgates.equipment.BluntWeaponContent.register(modBus);
        com.huntersandgates.equipment.RangedWeaponContent.register(modBus);
        com.huntersandgates.equipment.ArmorContent.register(modBus);
        com.huntersandgates.equipment.AdvancedMetalContent.register(modBus);
        com.huntersandgates.equipment.SpecialtyArmorContent.register(modBus);
        com.huntersandgates.equipment.ArmorBlankContent.register(modBus);
        com.huntersandgates.equipment.EndgameMaterialContent.register(modBus);
        com.huntersandgates.equipment.ArtifactContent.register(modBus);
        com.huntersandgates.equipment.RankedCrystalContent.register(modBus);
        com.huntersandgates.equipment.RankedArmorContent.register(modBus);
        com.huntersandgates.equipment.ExceptionalGearContent.register(modBus);
        com.huntersandgates.equipment.SkillRunestoneContent.register(modBus);
        com.huntersandgates.equipment.MonsterMaterialContent.register(modBus);
        com.huntersandgates.bestiary.MonsterEntities.register(modBus);
        com.huntersandgates.immersion.ImmersionItems.ITEMS.register(modBus);
        com.huntersandgates.monster.MonsterEntities.TYPES.register(modBus);
        com.huntersandgates.entity.PowerSounds.SOUNDS.register(modBus);
        modBus.addListener(AppearanceNetwork::register);
        if (ModList.get().isLoaded("epicfight")) {
            com.huntersandgates.integration.epic.NativeNpcLocomotion.init(modBus);
        }
        modBus.addListener(this::commonSetup);
        modBus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent event)->event.put(PowerEntities.DECOY.get(),com.huntersandgates.entity.PowerDecoyEntity.attributes().build()));
        modBus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent event)->event.put(PowerEntities.SUMMON.get(),com.huntersandgates.entity.PowerSummonEntity.attributes().build()));
        modBus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent event)->event.put(PowerEntities.FROST_CONSTRUCT.get(),com.huntersandgates.entity.FrostConstructEntity.attributes().build()));
        modBus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent event)->event.put(PowerEntities.LAST_JUDGE.get(),com.huntersandgates.families.sans.ranged.RangedLastJudgeBossEntity.attributes().build()));
        modBus.addListener(com.huntersandgates.policy.network.PowerPolicyNetwork::register);
        modBus.addListener(com.huntersandgates.country.network.CountryNetwork::register);
        modBus.addListener(com.huntersandgates.society.network.SocietyNetwork::register);
        modBus.addListener(com.huntersandgates.immersion.WardrobeNetwork::register);
        modBus.addListener(com.huntersandgates.city.ui.CityTerminalNetwork::register);
        modBus.addListener(com.huntersandgates.tournament.network.TournamentNetwork::register);
        modBus.addListener(com.huntersandgates.history.HistoryArchiveNetwork::register);
        com.huntersandgates.worldgen.lostcities.LostCitiesIntegration.init(modBus);
        NeoForge.EVENT_BUS.register(PowerProfiles.class);
        NeoForge.EVENT_BUS.register(com.huntersandgates.bestiary.NativeMonsterMaterialDrops.class);
        NeoForge.EVENT_BUS.register(com.huntersandgates.equipment.NativeAegisDiscovery.class);
        NeoForge.EVENT_BUS.register(com.huntersandgates.equipment.SoulAnchorWard.class);
        NeoForge.EVENT_BUS.register(PowerCombat.class);
        NeoForge.EVENT_BUS.register(com.huntersandgates.entity.PowerFormationEntity.class);
        NeoForge.EVENT_BUS.register(com.huntersandgates.families.fire.PowerFieldEntity.class);
        NeoForge.EVENT_BUS.register(com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity.class);
        NeoForge.EVENT_BUS.register(PowerCommands.class);
        NeoForge.EVENT_BUS.register(com.huntersandgates.monarch.MonarchCommands.class);
        NeoForge.EVENT_BUS.register(com.huntersandgates.endgame.PrivateSystemArchive.class);
        NeoForge.EVENT_BUS.register(com.huntersandgates.endgame.PrivateSystemVault.class);
        NeoForge.EVENT_BUS.register(com.huntersandgates.endgame.PrivateSanctuary.class);
        NeoForge.EVENT_BUS.register(com.huntersandgates.endgame.SanctuaryFacilities.class);
        NeoForge.EVENT_BUS.register(com.huntersandgates.command.ArtifactCommands.class);
        NeoForge.EVENT_BUS.register(com.huntersandgates.command.SkillRunestoneCommands.class);
        NeoForge.EVENT_BUS.register(AppearanceCommands.class);
        if (ModList.get().isLoaded("hunter_society")) {
            NeoForge.EVENT_BUS.register(com.huntersandgates.command.GateCommands.class);
        }
        NeoForge.EVENT_BUS.register(com.huntersandgates.platform.PowerRuntime.class);
        NeoForge.EVENT_BUS.register(com.huntersandgates.platform.NpcPowerProfiles.class);
        NeoForge.EVENT_BUS.register(com.huntersandgates.platform.PowerOperations.class);
        NeoForge.EVENT_BUS.register(com.huntersandgates.policy.PowerPolicyServer.class);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            if (ModList.get().isLoaded("waystones") && ModList.get().isLoaded("balm")) {
                com.huntersandgates.integration.waystones.Alpha1Waystones.init();
            }
            PowerAbilities.register();
            com.huntersandgates.equipment.SkillRunestoneContent.registerAbilities();
            if (ModList.get().isLoaded("epicfight")) {
                EpicFightGuardBridge.register();
            }
        });
    }
}
