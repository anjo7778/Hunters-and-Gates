package com.huntersandgates.integration;

import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;

/** Read-only optional adapter to the locked ParCool action attachment.
 * Server reads its own synchronized state, not a new client-trusted payload.
 * Neither stamina, action state, camera nor collision is modified here. */
public final class ParCoolTraversalBridge {
    private ParCoolTraversalBridge(){}
    public static boolean isActionLocked(Player player){
        return player!=null&&ModList.get().isLoaded("parcool")&&Loaded.locked(player);
    }
    private static final class Loaded {
        private static boolean locked(Player player){
            var parkour=com.alrex.parcool.common.attachment.common.Parkourability.get(player);
            if(parkour==null)return false;
            for(var action:parkour.getList()){
                if(action.isDoing()&&TraversalCastPolicy.ownsFullBody(action.getClass().getSimpleName()))return true;
            }
            return false;
        }
    }
}
