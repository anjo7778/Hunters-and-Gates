package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.families.sans.ColossusSessions;
import com.huntersandgates.families.sans.OsteoforgeEquipmentEscrow;
import com.huntersandgates.families.sans.RangedLegacyHallCustody;
import com.huntersandgates.families.sans.SansNativePassives;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.platform.extensions.FamilyConstructs;
import com.huntersandgates.platform.extensions.FamilyModules;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;

/** Actual original owners settle current custody; no archived NBT is loaded,
 * no item is reconstructed and no result certifies a new trial or Authority. */
final class RangedLegacyCleanup {
    enum Result { SETTLED,PENDING,QUARANTINED }
    record Outcome(Result result,ServerLevel returnedWorld){}
    private RangedLegacyCleanup(){}
    static Outcome retire(ServerPlayer p,RangedLegacyArchive.Receipt archive){
        if(!RangedLegacyArchive.canBeginCleanup(p,archive))return new Outcome(Result.QUARANTINED,p.serverLevel());
        var journal=RangedLegacyHallCustody.inspect(p);
        if(journal.status()==RangedLegacyHallCustody.Status.QUARANTINED)return new Outcome(Result.QUARANTINED,p.serverLevel());
        if(RangedLegacyHallCustody.recover(journal)!=RangedLegacyHallCustody.Recovery.RECOVERED)return new Outcome(Result.PENDING,p.serverLevel());
        var returnedWorld=p.serverLevel();
        boolean settled=true;
        FamilyModules.retireFeedback(p,"sans");
        if(!ColossusSessions.retireForRangedMigration(p))settled=false;
        if(!FamilyConstructs.retireFamily(p,"sans"))settled=false;
        if(PowerRuntime.retireFamily(p,PowerFamily.SANS)==PowerRuntime.StatusRelease.PENDING)settled=false;
        PowerOperations.retireFamily(p,PowerFamily.SANS);
        PowerCombat.retireTrackedFamily(p,PowerFamily.SANS);
        SansNativePassives.retireForRangedMigration(p);
        var equipment=OsteoforgeEquipmentEscrow.recover(p);
        if(equipment==OsteoforgeEquipmentEscrow.Recovery.QUARANTINED)return new Outcome(Result.QUARANTINED,returnedWorld);
        if(equipment==OsteoforgeEquipmentEscrow.Recovery.WAIT_FOR_SPACE)settled=false;
        RangedNativeCooldownMigration.preservePausedGroupDeadlines(p);
        var after=RangedLegacyHallCustody.inspect(p);
        if(after.status()==RangedLegacyHallCustody.Status.QUARANTINED||p.level()!=returnedWorld)return new Outcome(Result.QUARANTINED,returnedWorld);
        if(after.status()!=RangedLegacyHallCustody.Status.NONE)settled=false;
        return new Outcome(settled?Result.SETTLED:Result.PENDING,returnedWorld);
    }
}
