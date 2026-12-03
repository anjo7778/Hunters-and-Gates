package com.huntersandgates.test.client;

import com.huntersandgates.monster.MonsterSocietyServer;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.solocraft.init.SololevelingModEntities;

/** Test-only native tag callback, public Association packet and visible report card. */
public final class NativeSocietyMonsterClientProbe {
    private static Mob escapee;
    private static UUID incident;
    private static boolean reported,shown;
    private NativeSocietyMonsterClientProbe() {}
    public static String rowId() { return "outbreak-" + incident; }
    public static UUID incidentId() { return incident; }
    public static Map<String,Object> evidence() { return Map.of("native_escape_observed",reported,"public_association_card_rendered",shown); }
    public static void prepare(ServerPlayer player) {
        incident=UUID.randomUUID();
        escapee=SololevelingModEntities.GOBLIN_CLUB.get().create(player.serverLevel());
        if(escapee==null)throw new IllegalStateException("Missing pinned native escaped goblin");
        escapee.setNoAi(true);escapee.setNoGravity(true);escapee.setInvulnerable(true);
        escapee.setPos(player.getX(),player.getY(),player.getZ()+8);
        if(!player.serverLevel().addFreshEntity(escapee))throw new IllegalStateException("Native report fixture could not join");
        try {
            Class<?> manager=Class.forName("com.nexshey.huntersociety.gate.GateBreakResponseManager");
            Method tag=manager.getDeclaredMethod("tagEscapedMob",Mob.class,UUID.class,int.class,String.class,BlockPos.class);tag.setAccessible(true);
            tag.invoke(null,escapee,incident,5,"Rendered test breach",escapee.blockPosition());
        } catch(ReflectiveOperationException failure){throw new IllegalStateException("Pinned native escape callback changed",failure);}
        reported=MonsterSocietyServer.crisisReports(player).stream().anyMatch(r->r.id().equals(incident));
        if(!reported)throw new IllegalStateException("A witnessed actual native escape must reach public Association reports");
    }
    public static void shown() { shown=true; }
    public static UUID defeatForStory(ServerPlayer player) {
        if(escapee==null||!escapee.isAlive()||escapee.level()!=player.level())
            throw new IllegalStateException("Defense fixture must start with its actual original living escapee");
        UUID target=escapee.getUUID();
        // Explicit fixture damage, not a melee animation test. The real native LivingDeathEvent
        // must attribute the damage to the authenticated player and commit the native casualty.
        escapee.setInvulnerable(false);
        escapee.hurt(player.damageSources().playerAttack(player),1_000_000);
        if(!escapee.isDeadOrDying())throw new IllegalStateException("Player-attributed fixture damage did not defeat the original escapee");
        return target;
    }
    public static void cleanup(ServerPlayer player) {
        if(escapee!=null) {
            if(!escapee.isDeadOrDying())throw new IllegalStateException("No cleanup before the actual native defeat");
            escapee.discard();escapee=null;
        }
    }
}
