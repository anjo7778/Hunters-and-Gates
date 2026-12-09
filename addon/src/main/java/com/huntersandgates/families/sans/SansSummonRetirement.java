package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Retires the player summon while retaining its registered and saved compatibility identities. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class SansSummonRetirement {
    private SansSummonRetirement(){}
    public static boolean retired(String id){return ColossusSkillRules.ID.equals(id);}

    /** Clears only exact obsolete native slots; learned skills and durable certificates remain owned. */
    public static boolean migrate(ServerPlayer player){
        if(player==null||!player.server.isSameThread()||!PowerCombat.eligible(player,PowerFamily.SANS))return false;
        var ability=PowerCatalog.get().abilities().get(ColossusSkillRules.ID);if(ability==null)return false;
        boolean changed=false;
        for(int slot=1;slot<=NativeHunterAccess.SKILL_SLOTS;slot++)
            changed|=NativeHunterAccess.clearObsoleteSlot(player,slot,ability.name());
        return changed;
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event){
        if(event.getEntity() instanceof ServerPlayer player&&player.tickCount%20==0)migrate(player);
    }
    @SubscribeEvent public static void obsoleteEntity(EntityJoinLevelEvent event){
        if(!event.getLevel().isClientSide()&&(event.getEntity() instanceof ColossusBody
                ||event.getEntity() instanceof ColossusLeaseAnchor))event.setCanceled(true);
    }
}
