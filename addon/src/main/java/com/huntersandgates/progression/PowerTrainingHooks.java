package com.huntersandgates.progression;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.*;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.LivingEntity;

/** Native facility/quest adapters validate their own saved records; no client may submit mastery claims. */
public final class PowerTrainingHooks {
    public record Request(UUID nativeRecord,String family){}
    public record Verified(UUID event,UUID session,UUID target,UUID character,String ability,MasteryEvidence.Kind kind,double magnitude,Set<MasteryEvidence.Tactic> tactics){}
    @FunctionalInterface public interface Provider {Optional<Verified> validate(MinecraftServer server,LivingEntity actor,Request request);}
    private static final Map<ResourceLocation,Provider> PROVIDERS=new LinkedHashMap<>();
    private PowerTrainingHooks(){}
    public static synchronized void register(ResourceLocation source,Provider validator){
        Objects.requireNonNull(source);Objects.requireNonNull(validator);
        if(PROVIDERS.size()>=16||PROVIDERS.putIfAbsent(source,validator)!=null)throw new IllegalStateException("Duplicate or excessive native training provider");
    }
    public static boolean submit(LivingEntity actor,ResourceLocation source,Request request){
        var server=actor.getServer();if(server==null||!server.isSameThread()||!PowerCombat.eligible(actor,PowerFamily.fromId(request.family()).orElse(null)))return false;
        Provider provider; synchronized(PowerTrainingHooks.class){provider=PROVIDERS.get(source);}
        if(provider==null)return false;
        var proof=provider.validate(server,actor,request).orElse(null);if(proof==null)return false;
        var holder=actor instanceof net.solocraft.entity.HunterEntity hunter?com.huntersandgates.society.SocietyPowerAccess.holder(hunter):com.huntersandgates.policy.PowerHolder.player(actor.getUUID());
        var ability=PowerCatalog.get().abilities().get(proof.ability());
        if(holder==null||!holder.id().equals(proof.character())||ability==null||!ability.family().equals(request.family())
                ||!PowerCombat.canUseAbility(actor,proof.ability())||!com.huntersandgates.platform.PowerEvolution.canUse(actor,ability))return false;
        var evidence=new MasteryEvidence(proof.event(),proof.session(),proof.target(),proof.ability(),proof.kind(),server.overworld().getGameTime(),proof.magnitude(),false,false,true,proof.tactics());
        return PowerProgression.observe(actor,request.family(),PowerMasteryCatalog.challenges(request.family()),evidence);
    }
}
