package com.huntersandgates.phone;

import com.huntersandgates.monster.MonsterSocietyServer;
import net.minecraft.server.level.ServerPlayer;

final class PhoneCrisisAlerts {
    private PhoneCrisisAlerts(){}
    static int poll(ServerPlayer player,boolean notify){
        // Only the existing detected report projection is consulted. Do not seed against absent/quarantined data.
        if(!player.server.isSameThread() || player.isRemoved()
                || player.server.getPlayerList().getPlayer(player.getUUID())!=player
                || MonsterSocietyServer.existingData(player.server)==null)return 0;
        var before=PhoneCrisisCheckpoint.read(player.hasData(PhoneProfiles.CRISES)?player.getData(PhoneProfiles.CRISES):null);
        if(before.isEmpty())return 0;
        var marks=MonsterSocietyServer.crisisReports(player).stream()
                .map(r->new PhoneCrisisCheckpoint.Mark(r.id(),r.phase().name(),r.reportedDay())).toList();
        var result=PhoneCrisisCheckpoint.observe(before.get(),marks,notify);
        if(!result.state().equals(before.get()))player.setData(PhoneProfiles.CRISES,PhoneCrisisCheckpoint.encode(result.state()));
        return result.alerts();
    }
}
