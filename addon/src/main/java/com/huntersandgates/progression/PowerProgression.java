package com.huntersandgates.progression;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.*;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.society.SocietyPowerAccess;
import com.mojang.logging.LogUtils;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;

/** Server-only extension of existing character storage; owns no XP, inventory, identity or energy. */
public final class PowerProgression{
    private record Parsed(CompoundTag source,PowerPortfolio value){}
    private static final Map<ServerPlayer,Parsed> CACHE=new WeakHashMap<>();
    private PowerProgression(){}
    public static Optional<PowerPortfolio> get(LivingEntity actor){
        if(actor.getServer()==null||!actor.getServer().isSameThread())return Optional.empty();
        if(actor instanceof ServerPlayer player){
            if(com.huntersandgates.classes.HunterAdvancements.definition(player).isPresent())
                return com.huntersandgates.classes.HunterAdvancements.portfolio(player);
            if(!player.hasData(PowerProfiles.PROGRESSION))return Optional.empty();
            var tag=player.getData(PowerProfiles.PROGRESSION);var cached=CACHE.get(player);
            if(cached!=null&&cached.source().equals(tag))return projectionMatches(player,cached.value())?Optional.of(cached.value()):Optional.empty();
            try{var value=PowerPortfolioNbt.read(tag);CACHE.put(player,new Parsed(tag.copy(),value));return projectionMatches(player,value)?Optional.of(value):Optional.empty();}
            catch(RuntimeException invalid){
                // Keep the original native attachment. No reset, draw, reward or partial overwrite.
                CACHE.put(player,new Parsed(tag.copy(),null));LogUtils.getLogger().warn("Preserved unreadable family progression; new progression is suspended: {}",invalid.getMessage());return Optional.empty();
            }
        }
        if(actor instanceof HunterEntity hunter&&SocietyPowerAccess.isManaged(hunter))return SocietyPowerAccess.portfolio(hunter);
        return Optional.empty();
    }
    public static void ensurePlayer(ServerPlayer player,boolean legacy){
        requireThread(player);
        if(com.huntersandgates.classes.HunterAdvancements.definition(player).isPresent()){
            com.huntersandgates.classes.HunterAdvancements.portfolio(player);return;
        }
        if(player.hasData(PowerProfiles.PROGRESSION)||!player.hasData(PowerProfiles.FAMILY))return;
        String raw=player.getData(PowerProfiles.FAMILY);
        if(!raw.startsWith("1:"))return;
        String family=raw.substring(2);
        try{
            var portfolio=PowerPortfolio.EMPTY.acquire(family);
            if(legacy){
                var learned=PowerCatalog.get().abilities().values().stream().filter(a->a.family().equals(family)
                        &&NativeHunterAccess.hasLearned(player,a.name())).map(PowerCatalog.Ability::id).toList();
                portfolio=portfolio.progress(family,FamilyProgress.BEGINNER.preserveLegacy(PowerMastery.BEGINNER,learned));
            }
            writePlayer(player,portfolio);
        }catch(IllegalArgumentException invalid){LogUtils.getLogger().warn("Preserved unsupported legacy family; no progression reroll was attempted.");}
    }
    /** Called only after the shared world owner has already validated and committed acquisition. */
    public static void selectAcquired(ServerPlayer player,String family){
        requireThread(player);ensurePlayer(player,true);
        var existing=get(player).orElseThrow(()->new IllegalStateException("Saved power progression is unavailable."));
        var holder=PowerHolder.player(player.getUUID());
        if(!PowerPolicyServer.ownedFamilies(player.server,holder).contains(family))throw new IllegalStateException("No authoritative acquisition claim.");
        writePlayer(player,existing.acquire(family).select(family));
    }
    public static void acquireAndSelect(ServerPlayer player,String family){
        requireThread(player);ensurePlayer(player,true);
        var existing=get(player).orElse(player.hasData(PowerProfiles.PROGRESSION)?null:PowerPortfolio.EMPTY);
        if(existing==null)throw new IllegalStateException("Saved power progression is quarantined; acquisition was not changed.");
        var next=existing.acquire(family).select(family);
        var encoded=PowerPortfolioNbt.write(next); // Validate bounded storage before claiming a unique family.
        var denial=PowerPolicyServer.tryAcquireAdditional(player.server,PowerHolder.player(player.getUUID()),family);
        if(denial.isPresent())throw new IllegalStateException(denial.get());
        player.setData(PowerProfiles.PROGRESSION,encoded);CACHE.put(player,new Parsed(encoded.copy(),next));
        player.setData(PowerProfiles.FAMILY,"1:"+family);
    }
    public static boolean owns(LivingEntity actor,String family){
        var portfolio=get(actor);if(portfolio.isPresent())return portfolio.get().owns(family);
        if(actor instanceof ServerPlayer p&&p.hasData(PowerProfiles.PROGRESSION))return false;
        return actor instanceof ServerPlayer p?PowerProfiles.family(p).filter(f->f.id().equals(family)).isPresent()
                :actor instanceof HunterEntity h&&com.huntersandgates.platform.NpcPowerProfiles.family(h).filter(f->f.id().equals(family)).isPresent();
    }
    public static PowerMastery earned(LivingEntity actor,String family){return get(actor).map(p->p.families().get(family)).map(FamilyProgress::earned).orElse(PowerMastery.BEGINNER);}
    public static PowerMastery effective(LivingEntity actor,String family){
        if(actor instanceof HunterEntity hunter)return SocietyPowerAccess.effectiveMastery(hunter,family).orElse(PowerMastery.BEGINNER);
        return earned(actor,family);
    }
    public static boolean legacyAbility(LivingEntity actor,String ability){
        var definition=PowerCatalog.get().abilities().get(ability);
        return definition!=null&&get(actor).map(p->p.families().get(definition.family())).map(p->p.legacyAbilities().contains(ability)).orElse(false);
    }
    /** Consumers submit only server-observed, authored milestones; this creates no spendable XP. */
    public static boolean observe(LivingEntity actor,String family,List<MasteryChallenge> challenges,MasteryEvidence event){
        requireThread(actor);if(!owns(actor,family)||!PowerPolicyServer.healthy(actor.getServer()))return false;
        var portfolio=get(actor).orElse(null);if(portfolio==null)return false;
        var current=portfolio.families().get(family);if(current==null)return false;
        List<MasteryChallenge> allowed=challenges;
        if(actor instanceof HunterEntity hunter){
            var cap=SocietyPowerAccess.maximumMastery(hunter,family).orElse(PowerMastery.BEGINNER);
            allowed=challenges.stream().filter(c->c.unlocks().ordinal()<=cap.ordinal()).toList();
        }
        var next=current.observe(allowed,event);if(next==current)return false;
        var updated=portfolio.progress(family,next);
        if(actor instanceof ServerPlayer p){writePlayer(p,updated);return true;}
        return actor instanceof HunterEntity h&&SocietyPowerAccess.updatePortfolio(h,portfolio.revision(),updated);
    }
    public static boolean updatePlayer(ServerPlayer player,long expectedRevision,PowerPortfolio next){
        requireThread(player);var previous=get(player).orElse(null);
        if(previous==null||previous.revision()!=expectedRevision||next.revision()<=expectedRevision)return false;
        if(!next.preserves(previous))return false;
        var held=PowerPolicyServer.ownedFamilies(player.server,PowerHolder.player(player.getUUID()));
        if(next.families().keySet().stream().anyMatch(f->!previous.owns(f)&&!held.contains(f)))return false;
        for(var entry:previous.families().entrySet()){
            var value=next.families().get(entry.getKey());var old=entry.getValue();
            if(value.earned().ordinal()<old.earned().ordinal()||!value.completed().containsAll(old.completed())||!value.legacyAbilities().containsAll(old.legacyAbilities()))return false;
        }
        writePlayer(player,next);return true;
    }
    private static void writePlayer(ServerPlayer player,PowerPortfolio portfolio){
        if(com.huntersandgates.classes.HunterAdvancements.definition(player).isPresent()){
            if(!com.huntersandgates.classes.HunterAdvancements.write(player,portfolio))
                throw new IllegalStateException("Saved class advancement is unavailable; original data was preserved.");
            return;
        }
        var tag=PowerPortfolioNbt.write(portfolio);player.setData(PowerProfiles.PROGRESSION,tag);CACHE.put(player,new Parsed(tag.copy(),portfolio));
        player.setData(PowerProfiles.FAMILY,"1:"+portfolio.primary());
    }
    private static boolean projectionMatches(ServerPlayer player,PowerPortfolio value){
        return value!=null&&player.hasData(PowerProfiles.FAMILY)&&player.getData(PowerProfiles.FAMILY).equals("1:"+value.primary());
    }
    private static void requireThread(LivingEntity actor){if(actor.getServer()==null||!actor.getServer().isSameThread())throw new IllegalStateException("Power progression requires its owning server thread.");}
}
