package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Versioned intent only. Native skills, equipment, mana, rewards and cooldowns have their existing owners. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class SansV2Loadouts {
    public static final int VERSION=2;
    private static final DeferredRegister<AttachmentType<?>> TYPES=DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES,HuntersGates.ID);
    public static final Supplier<AttachmentType<CompoundTag>> DATA=TYPES.register("sans_v2_loadout",
            ()->AttachmentType.builder(()->new CompoundTag()).serialize(CompoundTag.CODEC).copyOnDeath().build());
    private SansV2Loadouts(){}
    static void register(IEventBus bus){TYPES.register(bus);}
    private static boolean owner(ServerPlayer p){return p!=null&&p.server.isSameThread()&&PowerCombat.eligible(p,PowerFamily.SANS);}
    private static boolean supported(ServerPlayer p){return !p.hasData(DATA)||p.getData(DATA).getInt("version")==VERSION;}
    public static boolean usable(ServerPlayer p,String id){
        var a=PowerCatalog.get().abilities().get(id);
        return owner(p)&&a!=null&&a.family().equals("sans")&&!SansV2Powers.retired(id)
                &&NativeHunterAccess.hasLearned(p,a.name())&&PowerEvolution.canUse(p,a);
    }
    public static String selected(ServerPlayer p,SansV2Powers power){
        if(p.hasData(DATA)&&supported(p)){
            String id=p.getData(DATA).getCompound("selected").getString(power.id());
            if(power.techniques().contains(id))return id;
        }
        return power.techniques().stream().filter(id->usable(p,id)).findFirst().orElse(power.baseline());
    }
    public static boolean parallelSoulQualified(ServerPlayer p){return usable(p,"sans_soul_marionette")&&usable(p,"sans_soul_dominion")&&SansQualification.newTranscendent(p);}
    public static int soulTargets(ServerPlayer p){return p.hasData(DATA)&&supported(p)?Math.clamp(p.getData(DATA).getInt("soul_targets"),1,4):1;}
    public static boolean select(ServerPlayer p,SansV2Powers power,String technique){
        if(!owner(p)||!supported(p)||!power.techniques().contains(technique)||!usable(p,technique))return false;
        migrate(p);
        var next=p.getData(DATA).copy();var choices=next.getCompound("selected");choices.putString(power.id(),technique);next.put("selected",choices);
        p.setData(DATA,next);replaceSlots(p,power,technique);return true;
    }
    private static void replaceSlots(ServerPlayer p,SansV2Powers power,String id){
        var a=PowerCatalog.get().abilities().get(id);if(a==null||!usable(p,id))return;
        for(int slot=1;slot<=16;slot++){
            String name=NativeHunterAccess.equipped(p,slot);
            boolean same=power.techniques().stream().map(PowerCatalog.get().abilities()::get).filter(Objects::nonNull).anyMatch(t->t.name().equals(name));
            if(same)NativeHunterAccess.equip(p,a.name(),slot);
        }
    }
    public static boolean cycle(ServerPlayer p,SansV2Powers power,int direction){
        var list=power.techniques().stream().filter(id->usable(p,id)).toList();if(list.isEmpty())return false;
        int current=list.indexOf(selected(p,power));return select(p,power,list.get(Math.floorMod(current+direction,list.size())));
    }
    public static boolean preset(ServerPlayer p,int index,boolean save){
        if(!owner(p)||!supported(p)||index<1||index>4)return false;migrate(p);
        var next=p.getData(DATA).copy();var presets=next.getCompound("presets");String key=String.valueOf(index);
        if(save){
            var choices=new CompoundTag();for(var power:SansV2Powers.values())choices.putString(power.id(),selected(p,power));
            choices.put("blasters",SansBlasterProfiles.settingsSnapshot(p));choices.putString("placement",SansBlasterPlacement.snapshot(p).mode().id());
            choices.put("bones",p.getData(DATA).getCompound("bones").copy());
            choices.put("blaster_matrix",p.getData(DATA).getCompound("blaster_matrix").copy());
            choices.putBoolean("sustained_restoration",SansV2Restoration.selected(p));choices.putInt("soul_targets",soulTargets(p));
            choices.putInt("reserve",SansAutomaticControls.reserve(p));choices.putBoolean("automatic_blasters",SansAutomaticControls.blasters(p));choices.putBoolean("automatic_bones",SansAutomaticControls.bones(p));
            presets.put(key,choices);next.put("presets",presets);
        }else{
            if(!presets.contains(key,10))return false;var choices=presets.getCompound(key);
            if(choices.contains("blasters")&&!SansBlasterProfiles.canRestoreSettings(p,choices.getCompound("blasters"))
                    ||choices.contains("bones")&&!SansV2BoneProfiles.canRestore(p,choices.getCompound("bones"))
                    ||choices.contains("blaster_matrix")&&!SansV2BlasterMatrix.canRestore(p,choices.getCompound("blaster_matrix"))
                    ||choices.getBoolean("sustained_restoration")&&!SansV2Restoration.qualified(p)
                    ||choices.contains("soul_targets")&&(choices.getInt("soul_targets")<1||choices.getInt("soul_targets")>4||choices.getInt("soul_targets")>1&&!parallelSoulQualified(p))
                    ||choices.contains("placement")&&SansBlasterPlacement.Mode.parse(choices.getString("placement")).isEmpty()
                    ||choices.contains("reserve")&&(choices.getInt("reserve")<0||choices.getInt("reserve")>90))return false;
            // Whole-preset preflight: a stale qualification never partially changes a combat loadout.
            for(var power:SansV2Powers.values()){
                String id=choices.getString(power.id());
                if(!id.isEmpty()&&(!power.techniques().contains(id)||!usable(p,id))){
                    if(!id.equals(power.baseline())||usable(p,selected(p,power)))return false;
                }
            }
            next.put("selected",choices.copy());next.putInt("preset",index);
            if(choices.contains("bones"))next.put("bones",choices.getCompound("bones").copy());
            if(choices.contains("blaster_matrix"))next.put("blaster_matrix",choices.getCompound("blaster_matrix").copy());
            if(choices.contains("sustained_restoration"))next.putBoolean("sustained_restoration",choices.getBoolean("sustained_restoration"));
            if(choices.contains("soul_targets"))next.putInt("soul_targets",choices.getInt("soul_targets"));
        }
        p.setData(DATA,next);
        if(!save){
            var choices=presets.getCompound(key);
            if(choices.contains("blasters"))SansBlasterProfiles.restoreSettings(p,choices.getCompound("blasters"));
            if(choices.contains("placement"))SansBlasterPlacement.mode(p, SansBlasterPlacement.Mode.parse(choices.getString("placement")).orElseThrow());
            if(choices.contains("reserve")){
                SansAutomaticControls.configure(p,choices.getInt("reserve"),choices.getBoolean("automatic_blasters"));
                SansAutomaticControls.configureBones(p,choices.getBoolean("automatic_bones"));
            }
            for(var power:SansV2Powers.values())replaceSlots(p,power,selected(p,power));
        }return true;
    }
    /** Idempotent additive migration. Never touch earned IDs, journals, inventory, resource balances or rewards. */
    public static boolean migrate(ServerPlayer p){
        if(!owner(p)||!supported(p))return false;
        for(String id:List.of("sans_gaster_colossus","sans_soul_drain","sans_causality_lock")){
            var a=PowerCatalog.get().abilities().get(id);if(a==null)continue;
            for(int slot=1;slot<=16;slot++)NativeHunterAccess.clearObsoleteSlot(p,slot,a.name());
        }
        if(p.hasData(DATA))return true;
        var next=new CompoundTag();next.putInt("version",VERSION);next.put("selected",new CompoundTag());next.put("presets",new CompoundTag());
        p.setData(DATA,next);return true;
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post e){
        if(e.getEntity() instanceof ServerPlayer p&&p.tickCount%20==0)migrate(p);
    }
    /** These registered types were exclusively player-owned. Hostile Judgment bosses are a separate type. */
    @SubscribeEvent public static void obsoleteEntity(EntityJoinLevelEvent e){
        if(!e.getLevel().isClientSide()&&(e.getEntity() instanceof ColossusBody||e.getEntity() instanceof ColossusLeaseAnchor))e.setCanceled(true);
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent e){
        var root=Commands.literal("huntersans");
        var powers=Commands.literal("power").then(Commands.argument("power",StringArgumentType.word())
                .suggests((c,b)->SharedSuggestionProvider.suggest(Arrays.stream(SansV2Powers.values()).map(SansV2Powers::id),b))
                .then(Commands.literal("next").executes(c->change(c.getSource().getPlayerOrException(),StringArgumentType.getString(c,"power"),1)))
                .then(Commands.literal("previous").executes(c->change(c.getSource().getPlayerOrException(),StringArgumentType.getString(c,"power"),-1)))
                .then(Commands.literal("cast").executes(c->{
                    var p=c.getSource().getPlayerOrException();var power=SansV2Powers.parse(StringArgumentType.getString(c,"power")).orElse(null);
                    if(power==null||!usable(p,selected(p,power)))return 0;
                    HunterAbilityRegistry.cast(p,PowerCatalog.get().abilities().get(selected(p,power)).name());return 1;
                }))
                .then(Commands.literal("select").then(Commands.argument("technique",StringArgumentType.word())
                        .suggests((c,b)->SharedSuggestionProvider.suggest(SansV2Powers.parse(StringArgumentType.getString(c,"power")).map(SansV2Powers::techniques).orElse(List.of()),b))
                        .executes(c->{var p=c.getSource().getPlayerOrException();var power=SansV2Powers.parse(StringArgumentType.getString(c,"power")).orElse(null);
                            return result(p,power!=null&&select(p,power,StringArgumentType.getString(c,"technique")));}))));
        root.then(powers);
        root.then(Commands.literal("soul").then(Commands.literal("targets").then(Commands.argument("count",IntegerArgumentType.integer(1,4)).executes(c->{
            var p=c.getSource().getPlayerOrException();int count=IntegerArgumentType.getInteger(c,"count");
            if(!owner(p)||!supported(p)||count>1&&!parallelSoulQualified(p))return result(p,false);
            migrate(p);var next=p.getData(DATA).copy();next.putInt("soul_targets",count);p.setData(DATA,next);return result(p,true);
        }))));
        for(boolean save:new boolean[]{true,false})root.then(Commands.literal("preset").then(Commands.literal(save?"save":"load")
                .then(Commands.argument("slot",IntegerArgumentType.integer(1,4)).executes(c->{var p=c.getSource().getPlayerOrException();
                    return result(p,preset(p,IntegerArgumentType.getInteger(c,"slot"),save));}))));
        e.getDispatcher().register(root);
    }
    private static int change(ServerPlayer p,String id,int direction){return result(p,SansV2Powers.parse(id).map(power->cycle(p,power,direction)).orElse(false));}
    private static int result(ServerPlayer p,boolean ok){
        p.displayClientMessage(Component.literal(ok?"Sans technique loadout updated. Existing paid sources keep their original profile.":"Select an owned, learned technique with its earned qualification; saved future versions are preserved."),true);
        SansMenuNetwork.send(p,false);return ok?1:0;
    }
}
