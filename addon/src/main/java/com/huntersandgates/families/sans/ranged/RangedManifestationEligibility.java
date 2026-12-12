package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.classes.HunterAdvancements;
import com.huntersandgates.platform.PowerCatalog;
import net.minecraft.server.level.ServerPlayer;

/** Read-only completed native Job gate. Neither mastery labels, level alone,
 * learned aliases nor Authority fragments grant this initial manifestation. */
public final class RangedManifestationEligibility {
    private RangedManifestationEligibility(){}
    public static boolean available(ServerPlayer player,PowerCatalog.Ability original){
        return player!=null&&player.server.isSameThread()&&player.isAlive()&&!player.isRemoved()
                &&original!=null&&original.id().equals(RangedManifestationRules.ROOT)&&original.family().equals("sans")
                &&PowerCatalog.get().abilities().get(original.id())==original
                &&RangedJobTrial.adopted(player)&&HunterAdvancements.permits(player,original)
                &&RangedJobTrial.completedNativeJob(player);
    }
}
