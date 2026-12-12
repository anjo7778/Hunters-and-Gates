package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.TrainingService;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.society.SocietyPowerAccess;
import com.huntersandgates.tournament.TournamentService;
import java.util.Locale;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.neoforged.fml.ModList;
import net.solocraft.entity.HunterEntity;

/** Automatic selection is stricter than the native "may damage" filter.
 * Native MageCombatHelper permits neutral living targets, including Secretary
 * (an actual Monster). That alone cannot identify an enemy for automation.
 * This adds no hostility, confirms no attack and changes no relationship. */
final class RangedHostility {
    // Exact protected named native NPCs observed in pinned SLHS1.0.11's
    // HunterThreatRules. Keep that protection when optional Society is absent.
    private static final Set<String> PROTECTED_NATIVE=Set.of("thomasandreentity","sungjinwooentity",
            "secretaryentity","trainingbotentity","chahaeinentity","baekyoonhoentity",
            "choijongentity","esilradiruentity","kaiselinentity");
    private RangedHostility(){}
    private static boolean protectedNative(LivingEntity target){
        if(ModList.get().isLoaded("hunter_society")&&RangedSocietyHostility.protectedNative(target))return true;
        for(Class<?> type=target.getClass();type!=null;type=type.getSuperclass()){
            var pack=type.getPackage();
            if(pack==null||!pack.getName().startsWith("net.solocraft.entity"))continue;
            String name=type.getSimpleName().toLowerCase(Locale.ROOT);
            if(PROTECTED_NATIVE.contains(name)||name.contains("vfx")||name.contains("aura")
                    ||name.contains("afterimage")||name.contains("deadbody")||name.contains("detecteye")||name.equals("magiceyeentity"))return true;
        }
        return false;
    }
    private static boolean recentlyAttacked(LivingEntity victim,LivingEntity attacker){
        return victim.getLastHurtByMob()==attacker
                &&Integer.toUnsignedLong(victim.tickCount-victim.getLastHurtByMobTimestamp())<=100;
    }
    static boolean allowed(LivingEntity actor,LivingEntity target,boolean explicitlyFocused){
        if(actor==null||target==null||actor.level()!=target.level()
                ||!NativeHunterAccess.isValidTarget(actor,target)||PowerTargets.ally(actor,target))return false;
        if(target instanceof AbstractVillager||target.getPersistentData().getBoolean(CityLifeService.CIVILIAN_TAG))return false;
        if(TournamentService.opponents(actor,target))return true;
        if(TrainingService.active(actor)&&target.getPersistentData().getBoolean(TrainingService.SIMULATION)
                &&TrainingService.allowedTarget(actor,target))return true;
        if(protectedNative(target))return false;
        if(actor instanceof HunterEntity hunter&&SocietyPowerAccess.isManaged(hunter))
            return SocietyPowerAccess.validTarget(hunter,target);
        if(actor instanceof ServerPlayer player&&target instanceof HunterEntity hunter
                &&ModList.get().isLoaded("hunter_society"))return RangedSocietyHostility.playerMayTarget(player,hunter);
        boolean provoked=recentlyAttacked(actor,target)||recentlyAttacked(target,actor);
        if(target instanceof ServerPlayer)return explicitlyFocused||provoked;
        boolean attacking=target instanceof Mob mob&&mob.getTarget()==actor;
        if(target instanceof NeutralMob neutral)return attacking||provoked||neutral.isAngryAt(actor);
        // Piglin's native Brain does not implement NeutralMob. Do not infer
        // hostility from its Monster superclass before an actual provocation.
        if(target instanceof Piglin)return attacking||provoked;
        return target instanceof Enemy||attacking||provoked;
    }
}
