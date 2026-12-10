package com.huntersandgates.progression;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.policy.*;
import com.huntersandgates.society.SocietyPowerAccess;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.entity.HunterEntity;

/** Server-only extension of existing character storage; owns no XP, inventory, identity or energy. */
public final class PowerProgression{
    private PowerProgression(){}
    public static Optional<PowerPortfolio> get(LivingEntity actor){
        if(actor.getServer()==null||!actor.getServer().isSameThread())return Optional.empty();
        if(actor instanceof ServerPlayer player){
            return com.huntersandgates.classes.HunterAdvancements.definition(player).isPresent()
                    ?com.huntersandgates.classes.HunterAdvancements.portfolio(player):Optional.empty();
        }
        if(actor instanceof HunterEntity hunter&&SocietyPowerAccess.isManaged(hunter)
                &&com.huntersandgates.classes.HunterAdvancements.definition(hunter).isPresent())return SocietyPowerAccess.portfolio(hunter);
        return Optional.empty();
    }
    public static void ensurePlayer(ServerPlayer player,boolean legacy){
        requireThread(player);
        if(com.huntersandgates.classes.HunterAdvancements.definition(player).isPresent())
            com.huntersandgates.classes.HunterAdvancements.portfolio(player);
    }
    /** Called only after the shared world owner has already validated and committed acquisition. */
    public static void selectAcquired(ServerPlayer player,String family){
        requireThread(player);
        throw new IllegalStateException("Independent family selection is retired; use the native hunter class and earned job.");
    }
    public static void acquireAndSelect(ServerPlayer player,String family){
        requireThread(player);
        throw new IllegalStateException("Independent family acquisition is retired; complete native class advancement instead.");
    }
    public static boolean owns(LivingEntity actor,String family){
        if(com.huntersandgates.classes.HunterClassAccess.role(actor).stream().flatMap(r->r.skills().stream())
                .map(id->PowerCatalog.get().abilities().get(id)).anyMatch(a->a!=null&&a.family().equals(family)))return true;
        return get(actor).map(p->p.owns(family)).orElse(false);
    }
    public static PowerMastery earned(LivingEntity actor,String family){return get(actor).map(p->p.families().get(family)).map(FamilyProgress::earned).orElse(PowerMastery.BEGINNER);}
    public static PowerMastery effective(LivingEntity actor,String family){
        if(get(actor).isEmpty())return PowerMastery.BEGINNER;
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
        throw new IllegalStateException("Ordinary classes have no independent family progression owner.");
    }
    private static void requireThread(LivingEntity actor){if(actor.getServer()==null||!actor.getServer().isSameThread())throw new IllegalStateException("Power progression requires its owning server thread.");}
}
