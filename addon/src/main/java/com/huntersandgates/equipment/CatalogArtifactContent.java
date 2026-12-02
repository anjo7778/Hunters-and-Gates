package com.huntersandgates.equipment;

import com.huntersandgates.HuntersGates;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import static com.huntersandgates.equipment.CatalogArtifactEffects.Mode;

/** Fixed reviewed accessory variants; reuse native item slots and the paid transaction. */
public final class CatalogArtifactContent {
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,HuntersGates.ID);
    public static final String SPENT="huntersgates:catalog_artifact_spent";
    public record Definition(String id,String family,String title,String slot,String grade,String rarity,
        int charges,int cooldown,CatalogArtifactEffects.Effect effect,String detail,String focus,String metal,String crystal,String catalyst)
        implements ArtifactActivation.Spec {
        public String key(){return "catalog_"+family;}
        public boolean discoveryOnly(){return grade.equals("OMEGA")||grade.equals("GOD");}
        public Item item(){return ITEMS_BY_ID.get(id).get();}
        public int remaining(ItemStack stack){
            if(stack==null||!stack.is(item())||stack.getCount()!=1)return 0;
            var data=stack.get(DataComponents.CUSTOM_DATA);
            if(data==null||!data.contains(SPENT))return charges;
            var root=data.copyTag();
            if(!root.contains(SPENT,Tag.TAG_INT))return 0;
            int used=root.getInt(SPENT);
            return used>=0&&used<charges?charges-used:0;
        }
        public boolean available(Player player,ItemStack stack){
            if(player==null||!player.isAlive()||player.isSpectator()||remaining(stack)==0)return false;
            return player instanceof ServerPlayer server?CatalogArtifactEffects.available(server,effect):player.level().isClientSide;
        }
        public ItemStack spent(ItemStack stack){
            int left=remaining(stack)-1;
            if(left<1)return ItemStack.EMPTY;
            var next=stack.copy();
            CustomData.update(DataComponents.CUSTOM_DATA,next,tag->tag.putInt(SPENT,charges-left));
            return next;
        }
        public boolean apply(ServerPlayer player){return CatalogArtifactEffects.apply(player,effect);}
    }
    private static final List<Definition> DEFINITIONS=List.of(
        new Definition("spatial_compass","spatial_compass","Spatial Compass","necklace","A","EPIC",6,600,new CatalogArtifactEffects.Effect(Mode.GATE_SCAN,null,0,0,64),"Find the nearest loaded bound datapack gate in your dimension.","spatial_compass_focus","huntersgates:orichalcum_ingot","sololeveling:mana_crystal_a","minecraft:compass"),
        new Definition("astral_compass","spatial_compass","Astral Compass","necklace","SS","EPIC",6,900,new CatalogArtifactEffects.Effect(Mode.GATE_SCAN,null,0,0,128),"Find the nearest loaded bound datapack gate in your dimension.","astral_compass_focus","huntersgates:abyssium_ingot","huntersgates:mana_crystal_ss","minecraft:compass"),
        new Definition("dimensional_ring","dimensional_ring","Dimensional Ring","ring","S","EPIC",5,1200,new CatalogArtifactEffects.Effect(Mode.BLINK,null,0,0,4),"Blink through a checked, unobstructed path to supported ground; no dimension crossing.","dimensional_ring_focus","huntersgates:aetherium_ingot","sololeveling:mana_crystal_s","minecraft:ender_pearl"),
        new Definition("voidstep_ring","dimensional_ring","Voidstep Ring","ring","EX","LEGENDARY",5,1800,new CatalogArtifactEffects.Effect(Mode.BLINK,null,0,0,6),"Blink through a checked, unobstructed path to supported ground; no dimension crossing.","voidstep_ring_focus","huntersgates:voidsteel_ingot","huntersgates:mana_crystal_ex","minecraft:ender_pearl"),
        new Definition("suppression_bracelet","suppression_bracelet","Suppression Bracelet","ring","A","EPIC",5,1200,new CatalogArtifactEffects.Effect(Mode.TARGET_STATUS,MobEffects.WEAKNESS,100,0,0),"Weaken one visible hostile's native physical attacks; not a mana or skill lock.","suppression_bracelet_focus","huntersgates:orichalcum_ingot","sololeveling:mana_crystal_a","minecraft:fermented_spider_eye"),
        new Definition("nullstrike_bracelet","suppression_bracelet","Nullstrike Bracelet","ring","SSS","LEGENDARY",5,1600,new CatalogArtifactEffects.Effect(Mode.TARGET_STATUS,MobEffects.WEAKNESS,160,1,0),"Weaken one visible hostile's native physical attacks; not a mana or skill lock.","nullstrike_bracelet_focus","huntersgates:astralite_ingot","huntersgates:mana_crystal_sss","minecraft:fermented_spider_eye"),
        new Definition("kinetic_gauntlet","kinetic_gauntlet","Kinetic Gauntlet","ring","B","RARE",6,800,new CatalogArtifactEffects.Effect(Mode.KNOCKBACK,null,0,0,0.6),"Repel one visible hostile using native knockback; no free family energy.","kinetic_gauntlet_focus","huntersgates:adamantite_ingot","sololeveling:mana_crystal_b","minecraft:piston"),
        new Definition("titan_gauntlet","kinetic_gauntlet","Titan Gauntlet","ring","X","MYTHICAL",5,1600,new CatalogArtifactEffects.Effect(Mode.KNOCKBACK,null,0,0,1.2),"Repel one visible hostile using native knockback; no free family energy.","titan_gauntlet_focus","huntersgates:primordium_ingot","huntersgates:mana_crystal_x","minecraft:piston"),
        new Definition("ember_ward","ember_ward","Ember Ward","necklace","B","RARE",6,1200,new CatalogArtifactEffects.Effect(Mode.SELF_STATUS,MobEffects.FIRE_RESISTANCE,200,0,0),"Temporary native fire resistance.","ember_ward_focus","huntersgates:adamantite_ingot","sololeveling:mana_crystal_b","minecraft:magma_cream"),
        new Definition("inferno_ward","ember_ward","Inferno Ward","necklace","S","EPIC",5,1800,new CatalogArtifactEffects.Effect(Mode.SELF_STATUS,MobEffects.FIRE_RESISTANCE,400,0,0),"Temporary native fire resistance.","inferno_ward_focus","huntersgates:aetherium_ingot","sololeveling:mana_crystal_s","minecraft:magma_cream"),
        new Definition("tidal_pendant","tidal_pendant","Tidal Pendant","necklace","C","RARE",8,1200,new CatalogArtifactEffects.Effect(Mode.SELF_STATUS,MobEffects.WATER_BREATHING,400,0,0),"Temporary water breathing.","tidal_pendant_focus","huntersgates:mithril_ingot","sololeveling:mana_crystal_c","minecraft:nautilus_shell"),
        new Definition("abyss_diver_pendant","tidal_pendant","Abyss Diver Pendant","necklace","A","EPIC",6,1800,new CatalogArtifactEffects.Effect(Mode.SELF_STATUS,MobEffects.WATER_BREATHING,800,0,0),"Temporary water breathing.","abyss_diver_pendant_focus","huntersgates:orichalcum_ingot","sololeveling:mana_crystal_a","minecraft:nautilus_shell"),
        new Definition("windstep_ring","windstep_ring","Windstep Ring","ring","C","RARE",8,900,new CatalogArtifactEffects.Effect(Mode.SELF_STATUS,MobEffects.MOVEMENT_SPEED,160,0,0),"Temporary native movement speed.","windstep_ring_focus","huntersgates:mithril_ingot","sololeveling:mana_crystal_c","minecraft:sugar"),
        new Definition("gale_strider_ring","windstep_ring","Gale Strider Ring","ring","S","EPIC",6,1400,new CatalogArtifactEffects.Effect(Mode.SELF_STATUS,MobEffects.MOVEMENT_SPEED,240,1,0),"Temporary native movement speed.","gale_strider_ring_focus","huntersgates:aetherium_ingot","sololeveling:mana_crystal_s","minecraft:sugar"),
        new Definition("feather_charm","feather_charm","Feather Charm","back","C","RARE",8,1000,new CatalogArtifactEffects.Effect(Mode.SELF_STATUS,MobEffects.SLOW_FALLING,200,0,0),"Temporary slow falling; no flight.","feather_charm_focus","huntersgates:mithril_ingot","sololeveling:mana_crystal_c","minecraft:phantom_membrane"),
        new Definition("skyfall_cloak","feather_charm","Skyfall Cloak","back","SS","EPIC",5,1600,new CatalogArtifactEffects.Effect(Mode.SELF_STATUS,MobEffects.SLOW_FALLING,400,0,0),"Temporary slow falling; no flight.","skyfall_cloak_focus","huntersgates:abyssium_ingot","huntersgates:mana_crystal_ss","minecraft:phantom_membrane"),
        new Definition("miners_seal","miners_seal","Miner's Seal","ring","B","RARE",7,1200,new CatalogArtifactEffects.Effect(Mode.SELF_STATUS,MobEffects.DIG_SPEED,200,0,0),"Temporary native mining haste; no change to ore yield.","miners_seal_focus","huntersgates:adamantite_ingot","sololeveling:mana_crystal_b","minecraft:clock"),
        new Definition("deepforge_seal","miners_seal","Deepforge Seal","ring","A","EPIC",6,1600,new CatalogArtifactEffects.Effect(Mode.SELF_STATUS,MobEffects.DIG_SPEED,320,1,0),"Temporary native mining haste; no change to ore yield.","deepforge_seal_focus","huntersgates:orichalcum_ingot","sololeveling:mana_crystal_a","minecraft:clock"),
        new Definition("clarity_pendant","clarity_pendant","Clarity Pendant","necklace","A","EPIC",6,1200,new CatalogArtifactEffects.Effect(Mode.CLEANSE,null,0,0,1),"Remove a bounded number of existing negative native effects.","clarity_pendant_focus","huntersgates:orichalcum_ingot","sololeveling:mana_crystal_a","minecraft:honey_bottle"),
        new Definition("purifying_amulet","clarity_pendant","Purifying Amulet","necklace","X","MYTHICAL",4,2400,new CatalogArtifactEffects.Effect(Mode.CLEANSE,null,0,0,2),"Remove a bounded number of existing negative native effects.","purifying_amulet_focus","huntersgates:primordium_ingot","huntersgates:mana_crystal_x","minecraft:honey_bottle"),
        new Definition("mercy_pendant","mercy_pendant","Mercy Pendant","necklace","C","RARE",6,900,new CatalogArtifactEffects.Effect(Mode.HEAL,null,0,0,4),"Instant bounded missing-health recovery.","mercy_pendant_focus","huntersgates:mithril_ingot","sololeveling:mana_crystal_c","minecraft:glistering_melon_slice"),
        new Definition("lifeweaver_pendant","mercy_pendant","Lifeweaver Pendant","necklace","S","EPIC",5,1500,new CatalogArtifactEffects.Effect(Mode.HEAL,null,0,0,8),"Instant bounded missing-health recovery.","lifeweaver_pendant_focus","huntersgates:aetherium_ingot","sololeveling:mana_crystal_s","minecraft:glistering_melon_slice"),
        new Definition("frost_ward","frost_ward","Frost Ward","necklace","B","RARE",8,900,new CatalogArtifactEffects.Effect(Mode.THAW,null,0,0,80),"Remove up to a fixed number of actual frozen ticks; not freeze immunity.","frost_ward_focus","huntersgates:adamantite_ingot","sololeveling:mana_crystal_b","minecraft:snowball"),
        new Definition("winterheart_ward","frost_ward","Winterheart Ward","necklace","SS","EPIC",6,1500,new CatalogArtifactEffects.Effect(Mode.THAW,null,0,0,200),"Remove up to a fixed number of actual frozen ticks; not freeze immunity.","winterheart_ward_focus","huntersgates:abyssium_ingot","huntersgates:mana_crystal_ss","minecraft:snowball"),
        new Definition("nightglass_charm","nightglass_charm","Nightglass Charm","necklace","C","RARE",7,1200,new CatalogArtifactEffects.Effect(Mode.SELF_STATUS,MobEffects.NIGHT_VISION,400,0,0),"Temporary native night vision; does not reveal invisible targets.","nightglass_charm_focus","huntersgates:mithril_ingot","sololeveling:mana_crystal_c","minecraft:golden_carrot"),
        new Definition("eclipse_lens","nightglass_charm","Eclipse Lens","necklace","A","EPIC",6,1800,new CatalogArtifactEffects.Effect(Mode.SELF_STATUS,MobEffects.NIGHT_VISION,800,0,0),"Temporary native night vision; does not reveal invisible targets.","eclipse_lens_focus","huntersgates:orichalcum_ingot","sololeveling:mana_crystal_a","minecraft:golden_carrot"),
        new Definition("bastion_ring","bastion_ring","Bastion Ring","ring","B","RARE",6,1200,new CatalogArtifactEffects.Effect(Mode.SELF_STATUS,MobEffects.DAMAGE_RESISTANCE,100,0,0),"Temporary native Resistance I; not immunity or a new defense pool.","bastion_ring_focus","huntersgates:adamantite_ingot","sololeveling:mana_crystal_b","minecraft:shulker_shell"),
        new Definition("citadel_ring","bastion_ring","Citadel Ring","ring","SS","EPIC",5,1800,new CatalogArtifactEffects.Effect(Mode.SELF_STATUS,MobEffects.DAMAGE_RESISTANCE,160,1,0),"Temporary native Resistance II; not immunity or a new defense pool.","citadel_ring_focus","huntersgates:abyssium_ingot","huntersgates:mana_crystal_ss","minecraft:shulker_shell"),
        new Definition("springheel_ring","springheel_ring","Springheel Ring","ring","C","RARE",7,900,new CatalogArtifactEffects.Effect(Mode.SELF_STATUS,MobEffects.JUMP,120,0,0),"Temporary native Jump Boost I; no immunity to falling.","springheel_ring_focus","huntersgates:mithril_ingot","sololeveling:mana_crystal_c","minecraft:rabbit_foot"),
        new Definition("skyrunner_band","springheel_ring","Skyrunner Band","ring","S","EPIC",5,1500,new CatalogArtifactEffects.Effect(Mode.SELF_STATUS,MobEffects.JUMP,200,1,0),"Temporary native Jump Boost II; no immunity to falling.","skyrunner_band_focus","huntersgates:aetherium_ingot","sololeveling:mana_crystal_s","minecraft:rabbit_foot"),
        new Definition("valor_band","valor_band","Valor Band","ring","B","RARE",6,1200,new CatalogArtifactEffects.Effect(Mode.SELF_STATUS,MobEffects.DAMAGE_BOOST,100,0,0),"Temporary native Strength I; not a separate damage multiplier.","valor_band_focus","huntersgates:adamantite_ingot","sololeveling:mana_crystal_b","minecraft:blaze_powder"),
        new Definition("warheart_band","valor_band","Warheart Band","ring","SS","EPIC",5,1800,new CatalogArtifactEffects.Effect(Mode.SELF_STATUS,MobEffects.DAMAGE_BOOST,140,1,0),"Temporary native Strength II; not a separate damage multiplier.","warheart_band_focus","huntersgates:abyssium_ingot","huntersgates:mana_crystal_ss","minecraft:blaze_powder"),
        new Definition("cinderbreak_seal","cinderbreak_seal","Cinderbreak Seal","necklace","B","RARE",6,900,new CatalogArtifactEffects.Effect(Mode.FIRE_REDUCE,null,0,0,80),"Remove up to 80 actual remaining fire ticks; not fire immunity.","cinderbreak_seal_focus","huntersgates:adamantite_ingot","sololeveling:mana_crystal_b","minecraft:wet_sponge"),
        new Definition("ashen_refuge","cinderbreak_seal","Ashen Refuge","necklace","S","EPIC",5,1200,new CatalogArtifactEffects.Effect(Mode.FIRE_REDUCE,null,0,0,240),"Remove up to 240 actual remaining fire ticks; not fire immunity.","ashen_refuge_focus","huntersgates:aetherium_ingot","sololeveling:mana_crystal_s","minecraft:wet_sponge"),
        new Definition("breathstone","breathstone","Breathstone","necklace","C","RARE",7,900,new CatalogArtifactEffects.Effect(Mode.AIR_RESTORE,null,0,0,60),"Restore up to 60 missing native air ticks, without water breathing.","breathstone_focus","huntersgates:mithril_ingot","sololeveling:mana_crystal_c","minecraft:kelp"),
        new Definition("abyssal_lung","breathstone","Abyssal Lung","necklace","SS","EPIC",5,1400,new CatalogArtifactEffects.Effect(Mode.AIR_RESTORE,null,0,0,140),"Restore up to 140 missing native air ticks, without water breathing.","abyssal_lung_focus","huntersgates:abyssium_ingot","huntersgates:mana_crystal_ss","minecraft:kelp"),
        new Definition("hunters_mark","hunters_mark","Hunter's Mark","ring","A","EPIC",6,1200,new CatalogArtifactEffects.Effect(Mode.TARGET_STATUS,MobEffects.GLOWING,120,0,0),"Mark one aimed, visible hostile with native glowing for six seconds; no search through walls.","hunters_mark_focus","huntersgates:orichalcum_ingot","sololeveling:mana_crystal_a","minecraft:spectral_arrow"),
        new Definition("truthseeker_eye","hunters_mark","Truthseeker Eye","ring","SS","EPIC",5,1800,new CatalogArtifactEffects.Effect(Mode.TARGET_STATUS,MobEffects.GLOWING,240,0,0),"Mark one aimed, visible hostile with native glowing for twelve seconds; no search through walls.","truthseeker_eye_focus","huntersgates:abyssium_ingot","huntersgates:mana_crystal_ss","minecraft:spectral_arrow"),
        new Definition("snare_seal","snare_seal","Snare Seal","ring","B","RARE",7,900,new CatalogArtifactEffects.Effect(Mode.TARGET_STATUS,MobEffects.MOVEMENT_SLOWDOWN,60,0,0),"Apply native Slowness I to one aimed, visible hostile.","snare_seal_focus","huntersgates:adamantite_ingot","sololeveling:mana_crystal_b","minecraft:cobweb"),
        new Definition("gravitic_binding","snare_seal","Gravitic Binding","ring","SSS","LEGENDARY",5,1800,new CatalogArtifactEffects.Effect(Mode.TARGET_STATUS,MobEffects.MOVEMENT_SLOWDOWN,100,1,0),"Apply native Slowness II to one aimed, visible hostile; not a stun or full power lock.","gravitic_binding_focus","huntersgates:astralite_ingot","huntersgates:mana_crystal_sss","minecraft:cobweb"),
        new Definition("field_medic_charm","field_medic_charm","Field Medic Charm","necklace","C","RARE",6,1000,new CatalogArtifactEffects.Effect(Mode.ALLY_HEAL,null,0,0,4),"Heal up to four missing health on the nearest visible injured native ally within eight blocks, excluding yourself.","field_medic_charm_focus","huntersgates:mithril_ingot","sololeveling:mana_crystal_c","minecraft:ghast_tear"),
        new Definition("lifebond_pendant","field_medic_charm","Lifebond Pendant","necklace","S","EPIC",5,1600,new CatalogArtifactEffects.Effect(Mode.ALLY_HEAL,null,0,0,8),"Heal up to eight missing health on the nearest visible injured native ally within eight blocks, excluding yourself.","lifebond_pendant_focus","huntersgates:aetherium_ingot","sololeveling:mana_crystal_s","minecraft:ghast_tear"),
        new Definition("purity_seal","purity_seal","Purity Seal","necklace","B","RARE",6,1200,new CatalogArtifactEffects.Effect(Mode.ALLY_CLEANSE,null,0,0,1),"Remove one negative native effect from the nearest visible afflicted native ally within eight blocks, excluding yourself.","purity_seal_focus","huntersgates:adamantite_ingot","sololeveling:mana_crystal_b","minecraft:honeycomb"),
        new Definition("sanctum_relic","purity_seal","Sanctum Relic","necklace","X","MYTHICAL",4,2400,new CatalogArtifactEffects.Effect(Mode.ALLY_CLEANSE,null,0,0,2),"Remove up to two negative native effects from the nearest visible afflicted native ally within eight blocks, excluding yourself.","sanctum_relic_focus","huntersgates:primordium_ingot","huntersgates:mana_crystal_x","minecraft:honeycomb"),
        new Definition("scouts_beacon","scouts_beacon","Scout's Beacon","necklace","C","RARE",6,1000,new CatalogArtifactEffects.Effect(Mode.ALLY_STATUS,MobEffects.MOVEMENT_SPEED,120,0,0),"Grant Speed I for six seconds to the nearest visible eligible ally; excludes the wearer.","scouts_beacon_focus","huntersgates:mithril_ingot","sololeveling:mana_crystal_c","minecraft:redstone"),
        new Definition("pathfinder_standard","scouts_beacon","Pathfinder Standard","necklace","SS","EPIC",5,1800,new CatalogArtifactEffects.Effect(Mode.ALLY_STATUS,MobEffects.MOVEMENT_SPEED,200,1,0),"Grant Speed II for ten seconds to the nearest visible eligible ally; excludes the wearer.","pathfinder_standard_focus","huntersgates:abyssium_ingot","huntersgates:mana_crystal_ss","minecraft:redstone"),
        new Definition("iron_covenant","iron_covenant","Iron Covenant","necklace","B","RARE",6,1200,new CatalogArtifactEffects.Effect(Mode.ALLY_STATUS,MobEffects.ABSORPTION,100,0,0),"Grant native Absorption I to a nearby visible ally for five seconds, without replacing existing absorption.","iron_covenant_focus","huntersgates:adamantite_ingot","sololeveling:mana_crystal_b","minecraft:golden_apple"),
        new Definition("bulwark_emblem","iron_covenant","Bulwark Emblem","necklace","SSS","LEGENDARY",4,2200,new CatalogArtifactEffects.Effect(Mode.ALLY_STATUS,MobEffects.ABSORPTION,160,1,0),"Grant native Absorption II to a nearby visible ally for eight seconds, without replacing existing absorption.","bulwark_emblem_focus","huntersgates:astralite_ingot","huntersgates:mana_crystal_sss","minecraft:golden_apple"),
        new Definition("frostbind_sigil","frostbind_sigil","Frostbind Sigil","ring","B","RARE",6,1000,new CatalogArtifactEffects.Effect(Mode.TARGET_FREEZE,null,0,0,60),"Raise one visible hostile's native frozen ticks by up to sixty, capped at its native threshold; not a stun.","frostbind_sigil_focus","huntersgates:adamantite_ingot","sololeveling:mana_crystal_b","minecraft:packed_ice"),
        new Definition("winters_grasp","frostbind_sigil","Winter's Grasp","ring","SSS","LEGENDARY",5,1800,new CatalogArtifactEffects.Effect(Mode.TARGET_FREEZE,null,0,0,140),"Raise one visible hostile's native frozen ticks by up to 140, capped at its native threshold; not a stun.","winters_grasp_focus","huntersgates:astralite_ingot","huntersgates:mana_crystal_sss","minecraft:packed_ice"),
        new Definition("emberfang_seal","emberfang_seal","Emberfang Seal","ring","B","RARE",6,1200,new CatalogArtifactEffects.Effect(Mode.TARGET_IGNITE,null,0,0,60),"Ignite one visible fire-susceptible hostile for up to three seconds; never shorten an existing fire duration.","emberfang_seal_focus","huntersgates:adamantite_ingot","sololeveling:mana_crystal_b","minecraft:fire_charge"),
        new Definition("dragonfire_signet","emberfang_seal","Dragonfire Signet","ring","SS","EPIC",5,2000,new CatalogArtifactEffects.Effect(Mode.TARGET_IGNITE,null,0,0,120),"Ignite one visible fire-susceptible hostile for up to six seconds; never shorten an existing fire duration.","dragonfire_signet_focus","huntersgates:abyssium_ingot","huntersgates:mana_crystal_ss","minecraft:fire_charge"),
        new Definition("soul_anchor","soul_anchor","Soul Anchor","necklace","X","MYTHICAL",2,3600,new CatalogArtifactEffects.Effect(Mode.SOUL_WARD,null,300,0,0),"Arm a fifteen-second ward against one otherwise fatal eligible native health-damage hit; consumes a charge when armed. Does not stop bypass-invulnerability damage.","soul_anchor_focus","huntersgates:primordium_ingot","huntersgates:mana_crystal_x","minecraft:echo_shard"),
        new Definition("monarchs_crown","monarchs_crown","Monarch's Crown","necklace","GOD","DIVINE",3,3600,new CatalogArtifactEffects.Effect(Mode.SUMMON_RALLY,null,0,0,8),"Restore up to eight missing health to each of up to four nearby visible summons owned by your live native power-runtime leases; no new summons, resurrection, Authority or extra lifetime.",null,null,null,null),
        new Definition("nullstone_relic","nullstone_relic","Nullstone Relic","ring","OMEGA","MYTHICAL",3,2400,new CatalogArtifactEffects.Effect(Mode.DISPEL,null,0,0,2),"Remove up to two reviewed temporary native combat buffs from one aimed visible hostile; no removal of innate powers or Authorities.",null,null,null,null)
    );
    private static final Map<String,Definition> BY_ID=DEFINITIONS.stream().collect(java.util.stream.Collectors.toUnmodifiableMap(Definition::id,d->d));
    private static final Map<String,DeferredHolder<Item,Item>> FOCI=new LinkedHashMap<>();
    private static final Map<String,DeferredHolder<Item,AccessoryItem>> ITEMS_BY_ID=new LinkedHashMap<>();
    static {
        for(var d:DEFINITIONS){
            var rarity=Set.of("C","B","A","S").contains(d.grade())?Rarity.RARE:Rarity.EPIC;
            ITEMS_BY_ID.put(d.id(),ITEMS.register(d.id(),()->new AccessoryItem(d,new Item.Properties().rarity(rarity).stacksTo(1))));
            if(!d.discoveryOnly())FOCI.put(d.focus(),ITEMS.register(d.focus(),()->new Item(new Item.Properties().rarity(Rarity.UNCOMMON))));
        }
    }
    public static List<Definition> all(){return DEFINITIONS;}
    public static Optional<Definition> find(String id){return Optional.ofNullable(BY_ID.get(id));}
    public static Optional<Definition> find(ItemStack stack){
        if(stack==null||stack.isEmpty())return Optional.empty();
        var id=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id.getNamespace().equals(HuntersGates.ID)?find(id.getPath()).filter(d->stack.is(d.item())):Optional.empty();
    }
    public static boolean supportsCooldown(String key){return key!=null&&DEFINITIONS.stream().anyMatch(d->d.key().equals(key));}
    public static boolean isArtifactId(String id){return BY_ID.containsKey(id);}
    public static boolean isFocusId(String id){return FOCI.containsKey(id);}
    public static void register(IEventBus bus){ITEMS.register(bus);bus.addListener(CatalogArtifactContent::tabs);}
    private static void tabs(BuildCreativeModeTabContentsEvent event){
        if(event.getTabKey().equals(CreativeModeTabs.COMBAT))DEFINITIONS.stream().filter(d->!d.discoveryOnly()).forEach(d->event.accept(d.item()));
        if(ModList.get().isLoaded("slrforge")&&event.getTabKey().equals(CreativeModeTabs.INGREDIENTS))
            FOCI.values().forEach(h->event.accept(h.get()));
    }
    private static final class AccessoryItem extends Item{
        private final Definition definition;
        AccessoryItem(Definition d,Properties properties){super(properties);definition=d;}
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
            return ArtifactActivation.useInHand(definition,level,player,hand);
        }
        @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag){
            lines.add(Component.literal(definition.detail()).withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("Charges: "+definition.remaining(stack)+"/"+definition.charges()).withStyle(ChatFormatting.AQUA));
            lines.add(Component.literal("Shared family cooldown: "+definition.cooldown()/20+" seconds; requires awakening.").withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("Right-click or equip in "+definition.slot()+"; /hgartifact select "+definition.id()).withStyle(ChatFormatting.DARK_AQUA));
        }
    }
    private CatalogArtifactContent(){}
}
