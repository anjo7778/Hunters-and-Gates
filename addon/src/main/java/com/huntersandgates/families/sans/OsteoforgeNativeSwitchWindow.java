package com.huntersandgates.families.sans;

import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import yesman.epicfight.api.animation.types.EntityState;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/** Read-only native switch preflight; not a grant, custody check, or equipment mutation. */
public final class OsteoforgeNativeSwitchWindow {
    private OsteoforgeNativeSwitchWindow(){}
    public static boolean ready(ServerPlayer player){
        return player!=null&&player.getServer()!=null&&player.getServer().isSameThread()
                &&player.isAlive()&&!player.isRemoved()&&!player.isSpectator()
                &&!player.swinging&&!player.isUsingItem()&&!player.isPassenger()
                &&PowerCombat.eligible(player,PowerFamily.SANS)
                &&ModList.get().isLoaded("epicfight")&&ModList.get().isLoaded("wom")
                &&OsteoforgeNativeForms.completeNativeFallback()&&Loaded.ready(player);
    }
    private static final class Loaded {
        static boolean ready(ServerPlayer player){
            ServerPlayerPatch patch=EpicFightCapabilities.getServerPlayerPatch(player);
            if(patch==null||patch.isVanillaMode())return false;
            patch.updateEntityState();
            EntityState state=patch.getEntityState();
            return state!=null&&state.canSwitchHoldingItem()&&!patch.isStunned()&&!patch.isHoldingAny()
                    &&!state.attacking()&&!state.inaction()&&!state.hurt()&&!state.knockDown()&&state.canUseSkill();
        }
    }
}
