package com.huntersandgates.phone;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.citylife.CityLifeState;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/** Bounded named guest management over the existing deed ledger.
 * Only server-selected row targets are used by the held-phone lease. */
final class PhonePropertyAccess {
    private PhonePropertyAccess(){}
    static PhoneSafety.Evidence quote(ServerPlayer player,CityLifeState city,String target,PhoneSafety.Action action){
        if(!action.propertyGuest())return null;
        int split=target.lastIndexOf('|');if(split<1)return null;
        UUID guest;try{guest=UUID.fromString(target.substring(split+1));}catch(IllegalArgumentException invalid){return null;}
        var p=city.property(target.substring(0,split));
        if(p==null||!p.mayManage(player.getUUID())||guest.equals(player.getUUID())
                ||!InfrastructureServer.isReady(player.server.overworld(),p.id())
                ||InfrastructureServer.facility(player.server.overworld(),p.id()).isEmpty())return null;
        boolean grant=action==PhoneSafety.Action.GRANT_PROPERTY_GUEST;
        if(grant==p.guests().contains(guest)||grant&&p.guests().size()>=32)return null;
        var online=player.server.getPlayerList().getPlayer(guest);
        if(grant&&(online==null||!online.isAlive()||online.isRemoved()||online.isSpectator()))return null;
        String name=online==null?"Offline guest "+guest.toString().substring(0,8):online.getGameProfile().getName();
        return new PhoneSafety.Evidence(target,"deed:"+p.version()+":"+p.owner().id(),
                new PhoneSafety.Row(PhoneSafety.Kind.PROPERTY_ACCESS,PhoneInbox.clean((grant?"Grant · ":"Revoke · ")+name,PhoneSafety.MAX_TITLE),
                        PhoneInbox.clean(p.address()+" · "+(grant?"Allow use, not building alteration or ownership.":"Remove named permission; native safe-exit rules apply.")
                        +" Current guests: "+p.guests().size()+"/32.",PhoneSafety.MAX_DETAIL),action));
    }
    static List<PhoneSafety.Evidence> offers(ServerPlayer player,CityLifeState city){
        var result=new ArrayList<PhoneSafety.Evidence>();
        var owned=city.properties().stream().filter(p->p.mayManage(player.getUUID())&&InfrastructureServer.isReady(player.server.overworld(),p.id()))
                .sorted(Comparator.comparingDouble((CityLifeState.Property p)->InfrastructureServer.facility(player.server.overworld(),p.id())
                        .map(f->f.entrance().distSqr(player.blockPosition())).orElse(Double.MAX_VALUE)).thenComparing(CityLifeState.Property::id)).limit(3).toList();
        for(var p:owned){
            for(var guest:p.guests().stream().sorted().limit(4).toList())add(result,quote(player,city,p.id()+"|"+guest,PhoneSafety.Action.REVOKE_PROPERTY_GUEST));
            for(var guest:player.server.getPlayerList().getPlayers().stream().filter(g->!g.getUUID().equals(player.getUUID())&&!p.guests().contains(g.getUUID()))
                    .sorted(Comparator.comparing(ServerPlayer::getUUID)).limit(3).toList())
                add(result,quote(player,city,p.id()+"|"+guest.getUUID(),PhoneSafety.Action.GRANT_PROPERTY_GUEST));
        }
        return List.copyOf(result.stream().limit(10).toList());
    }
    private static void add(List<PhoneSafety.Evidence> list,PhoneSafety.Evidence e){if(e!=null)list.add(e);}
    static String execute(ServerPlayer player,CityLifeState city,PhoneSafety.Evidence expected){
        var fresh=quote(player,city,expected.target(),expected.row().action());
        if(!expected.equals(fresh))return "Property or guest authorization changed.";
        int split=expected.target().lastIndexOf('|');String id=expected.target().substring(0,split);
        UUID guest=UUID.fromString(expected.target().substring(split+1));
        var p=city.property(id);
        return CityLifeService.accessQuoted(player,id,p.version(),guest,expected.row().action()==PhoneSafety.Action.GRANT_PROPERTY_GUEST).message();
    }
}
