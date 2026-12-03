package com.huntersandgates.food;

import com.huntersandgates.food.economy.FoodEconomy;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.solocraft.entity.HunterEntity;
import net.solocraft.guild.GuildSavedData;

/** Optional Hunter Society adapter. It adopts existing identities, wallets and idle native bodies. */
public final class FoodSociety {
    private record Before(long gold,long meals){}
    private static final Map<MinecraftServer,Map<UUID,Before>> OBSERVED=new WeakHashMap<>();
    private FoodSociety(){}
    public static long wallet(ServerPlayer player){return PlayerGuildFunds.balance(player);}
    public static boolean spend(ServerPlayer player,long amount){return amount>=0&&PlayerGuildFunds.spend(player,amount);}
    public static boolean add(ServerPlayer player,long amount){return amount>=0&&PlayerGuildFunds.add(player,amount);}
    public static boolean guildMember(ServerPlayer player){
        var profile=HunterSocietySavedData.get(player.server.overworld()).getPlayerProfile(player.getUUID());
        return profile!=null&&profile.guildId!=null&&GuildSavedData.get(player.server.overworld()).getGuild(profile.guildId)!=null;
    }
    static void before(MinecraftServer server,FoodSavedData food){
        var data=HunterSocietySavedData.get(server.overworld());var observed=new LinkedHashMap<UUID,Before>();
        int visited=0;
        for(var p:data.allHunterProfiles()){
            if(p==null||p.hunterId==null)continue;
            HunterEntity actor=loaded(server,data,p);
            var citizen=food.economy.citizen(p.hunterId);
            if(citizen==null){
                if(actor==null||visited>=64||food.nativeHunters.size()>=256)continue;
                var site=FoodRuntime.nearestSite(food,FoodRuntime.position((ServerLevel)actor.level(),actor.blockPosition()));
                if(site==null||actor.distanceToSqr(Vec3.atCenterOf(site.counter()))>128*128)continue;
                food.economy.addCitizen(p.hunterId,p.name==null?"Hunter":p.name,FoodEconomy.CitizenKind.HUNTER,
                        FoodRuntime.position((ServerLevel)actor.level(),actor.blockPosition()),Math.clamp(p.marketGold,0,FoodEconomy.MAX_BALANCE));
                food.nativeHunters.add(p.hunterId);citizen=food.economy.citizen(p.hunterId);
            }
            if(!food.nativeHunters.contains(p.hunterId))continue;
            visited++;
            boolean validWallet=p.marketGold>=0&&p.marketGold<=FoodEconomy.MAX_BALANCE;
            boolean available=validWallet&&idle(p,server.overworld().getGameTime())&&(actor==null||actor.isAlive()&&actor.getTarget()==null);
            food.economy.setCitizenAvailability(p.hunterId,available);
            food.economy.setGuildMembership(p.hunterId,p.isGuildMember()&&p.slrGuildId!=null&&GuildSavedData.get(server.overworld()).getGuild(p.slrGuildId)!=null);
            if(!validWallet)continue;
            food.economy.setBalance(p.hunterId,Math.clamp(p.marketGold,0,FoodEconomy.MAX_BALANCE));
            if(actor!=null)food.economy.setCitizenPosition(p.hunterId,FoodRuntime.position((ServerLevel)actor.level(),actor.blockPosition()));
            if(actor!=null){
                FoodMeals.tick(actor);
                if(server.overworld().getGameTime()%40==0&&p.combatFatigue>0
                        &&(FoodMeals.active(actor,"stamina")||FoodMeals.active(actor,"recovery"))){
                    p.combatFatigue=Math.max(0,p.combatFatigue-1);data.setDirty();
                }
            }
            observed.put(p.hunterId,new Before(p.marketGold,citizen.mealsEaten()));
        }
        OBSERVED.put(server,observed);
    }
    static void after(MinecraftServer server,FoodSavedData food){
        var observed=OBSERVED.remove(server);if(observed==null)return;
        var data=HunterSocietySavedData.get(server.overworld());
        for(var entry:observed.entrySet()){
            var profile=data.getHunterProfile(entry.getKey());var citizen=food.economy.citizen(entry.getKey());
            if(profile==null||citizen==null)continue;
            long delta=citizen.balance()-entry.getValue().gold();
            // Server-thread tick ownership keeps both sides in one transaction; never replace unrelated funds.
            if(delta!=0){
                if(profile.marketGold!=entry.getValue().gold())throw new IllegalStateException("Native food wallet changed during settlement");
                profile.marketGold=citizen.balance();data.setDirty();
            }
            if(citizen.mealsEaten()>entry.getValue().meals()){
                var actor=loaded(server,data,profile);
                if(actor!=null){
                    var meal=citizen.lastMeal();
                    if(meal.startsWith("huntersgates:"))FoodMeals.eaten(actor,meal.substring("huntersgates:".length()));
                    actor.playSound(net.minecraft.sounds.SoundEvents.GENERIC_EAT,.6f,1f);
                }
                if(citizen.lastMeal().equals("huntersgates:high_protein_meal")){
                    profile.combatFatigue=Math.max(0,profile.combatFatigue-5);data.setDirty();
                }
            }
        }
    }
    static boolean eligible(MinecraftServer server,UUID id){
        var data=HunterSocietySavedData.get(server.overworld());var p=data.getHunterProfile(id);
        if(p==null||!idle(p,server.overworld().getGameTime()))return false;
        var entity=loaded(server,data,p);return entity==null||entity.isAlive()&&entity.getTarget()==null;
    }
    /** Native collection work may adopt only an already materialized, healthy idle Hunter identity. */
    static net.minecraft.world.entity.Mob collector(MinecraftServer server,UUID id){
        var data=HunterSocietySavedData.get(server.overworld());var profile=data.getHunterProfile(id);
        if(profile==null||!idle(profile,server.overworld().getGameTime()))return null;
        var actor=loaded(server,data,profile);
        return actor!=null&&actor.isAlive()&&actor.getTarget()==null?actor:null;
    }
    /** Identity lookup also works during the actual death event; it grants no work eligibility. */
    static UUID foodIdentity(MinecraftServer server,net.minecraft.world.entity.Entity entity){
        if(!(entity instanceof HunterEntity actor)||!HunterPresenceManager.isSocietyCombatant(actor))return null;
        var profile=HunterPresenceManager.profileFor(HunterSocietySavedData.get(server.overworld()),actor);
        return profile==null?null:profile.hunterId;
    }
    static boolean move(MinecraftServer server,FoodSavedData food,UUID id,BlockPos target,ServerLevel level){
        var data=HunterSocietySavedData.get(server.overworld());var p=data.getHunterProfile(id);
        if(p==null||!idle(p,server.overworld().getGameTime()))return false;
        var actor=loaded(server,data,p);
        if(actor==null)return !level.hasChunkAt(target)&&!level.hasChunkAt(new BlockPos((int)p.presenceX,(int)p.presenceY,(int)p.presenceZ));
        if(actor.level()!=level||!actor.isAlive()||actor.getTarget()!=null||!level.hasChunkAt(target))return false;
        if(actor.distanceToSqr(Vec3.atCenterOf(target))<=9){actor.getNavigation().stop();return true;}
        actor.getNavigation().moveTo(target.getX()+.5,target.getY(),target.getZ()+.5,.65);return false;
    }
    private static boolean idle(SocietyHunterProfile p,long now){
        return p.status==HunterLifeStatus.ACTIVE&&!p.retirementRequested&&p.injuryDaysRemaining<=0
                &&(p.operationalState==null||p.operationalState==HunterOperationalState.IDLE)
                &&!p.hasIndependentWorldActivity()&&!p.hasActivePublicContractReservation(now);
    }
    private static HunterEntity loaded(MinecraftServer server,HunterSocietySavedData data,SocietyHunterProfile p){
        if(p.presenceEntityId==null)return null;
        for(var level:server.getAllLevels()){
            var entity=level.getEntity(p.presenceEntityId);
            if(entity instanceof HunterEntity hunter&&HunterPresenceManager.isSocietyCombatant(hunter)
                    &&HunterPresenceManager.profileFor(data,hunter)==p)return hunter;
        }
        return null;
    }
}
