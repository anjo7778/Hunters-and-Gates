package com.huntersandgates.phone;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicState;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;

/** Remote structured queries to known, disclosed native NPCs. No fabricated native employment or relationship effects. */
final class PhoneChatService {
    private record Known(UUID id,String name,long met){}
    private record Lease(UUID actor,UUID token,long issued,List<Known> contacts){}
    private static final Map<ServerPlayer,Lease> LEASES=new WeakHashMap<>();
    private PhoneChatService(){}
    static void invalidate(ServerPlayer viewer){LEASES.remove(viewer);}
    static Optional<PhoneChat.State> read(ServerPlayer viewer){
        return PhoneChat.read(viewer.getUUID(),viewer.hasData(PhoneProfiles.CHATS)?viewer.getData(PhoneProfiles.CHATS):null);
    }
    private static void save(ServerPlayer viewer,PhoneChat.State state){viewer.setData(PhoneProfiles.CHATS,PhoneChat.encode(state));}
    private static Known known(ServerPlayer viewer,SocietyServicesState services,UUID id){
        var registration=services.civic().registration(id);
        var person=services.life().person(id);
        if(registration==null||registration.player()||registration.concealed()
                ||registration.status()!=CivicState.LicenseStatus.ACTIVE||person==null||!person.active()||person.dead())return null;
        long met=person.lastConversationWith(viewer.getUUID());
        if(met<0)return null;
        var p=SocietyServices.nativeData(viewer.server).getHunterProfile(id);
        if(p==null||p.status==HunterLifeStatus.DEAD||p.status==HunterLifeStatus.RETIRED||p.retirementRequested)return null;
        String name=PhoneInbox.clean(registration.name(),PhoneChat.MAX_NAME);
        return name.isBlank()?null:new Known(id,name,met);
    }
    static PhoneChat.Answer reply(ServerPlayer viewer,SocietyServicesState services,PhoneChat.Entry e){
        if(known(viewer,services,e.peer())==null)
            return new PhoneChat.Answer(PhoneChat.Status.UNAVAILABLE,"Contact is no longer available.");
        var p=SocietyServices.nativeData(viewer.server).getHunterProfile(e.peer());
        // Use the same native idle/injury boundary as LifeService. Busy NPCs leave a message pending.
        if(p.status!=HunterLifeStatus.ACTIVE||p.injuryDaysRemaining>0
                ||p.operationalState!=null&&p.operationalState!=HunterOperationalState.IDLE)return null;
        var person=services.life().person(e.peer());
        String answer=switch(e.topic()){
            case GREETING->"Hello. Thanks for checking in.";
            case AVAILABILITY->"I can talk now. Meet me in person to spend time together; no appointment is reserved.";
            case SERVICES->"My recorded career is "+person.career().name().replace('_',' ').toLowerCase(java.util.Locale.ROOT)
                    +". Use the native Society service to request eligible work.";
            case RECRUITMENT->"Recruitment decisions and contracts are handled through the native Guild office. No membership change is reserved here.";
        };
        return new PhoneChat.Answer(PhoneChat.Status.ANSWERED,answer);
    }
    private static PhoneChat.Update update(ServerPlayer viewer,SocietyServicesState services,PhoneChat.State before){
        var result=PhoneChat.advance(before,viewer.server.overworld().getGameTime(),e->reply(viewer,services,e));
        if(!result.state().equals(before))save(viewer,result.state());
        return result;
    }
    static int poll(ServerPlayer viewer){
        if(!viewer.hasData(PhoneProfiles.CHATS))return 0;
        var before=read(viewer);
        if(before.isEmpty()||before.get().entries().stream().noneMatch(e->e.status()==PhoneChat.Status.PENDING))return 0;
        var services=SocietyServices.state(viewer.server);
        return services==null?0:update(viewer,services,before.get()).answered();
    }
    static PhoneChat.View open(ServerPlayer viewer){
        CountryServer.requireThread(viewer.server);invalidate(viewer);
        var services=SocietyServices.state(viewer.server);var before=read(viewer);
        if(services==null||before.isEmpty())return PhoneChat.unavailable("Message records unavailable; preserved saved data was not replaced.");
        return snapshot(viewer,services,update(viewer,services,before.get()).state(),true,"Choose a Hunter you have met. Replies wait for actual availability. Reopen to refresh.");
    }
    private static PhoneChat.View snapshot(ServerPlayer viewer,SocietyServicesState services,PhoneChat.State state,boolean authorize,String notice){
        var contacts=services.life().people().stream().filter(p->p.lastConversationWith(viewer.getUUID())>=0)
                .map(p->known(viewer,services,p.id())).filter(java.util.Objects::nonNull)
                .sorted(Comparator.comparingLong(Known::met).reversed().thenComparing(Known::id)).limit(PhoneChat.MAX_CONTACTS).toList();
        var messages=new ArrayList<PhoneChat.Message>();
        for(var e:state.entries().stream().sorted(Comparator.comparingLong(PhoneChat.Entry::sent).reversed()
                .thenComparing(PhoneChat.Entry::id)).limit(PhoneChat.MAX_VISIBLE).toList()){
            var peer=known(viewer,services,e.peer());
            // A stored historical response may no longer expose a concealed/revoked identity or their service details.
            messages.add(peer==null?new PhoneChat.Message("Unavailable contact",e.topic(),PhoneChat.Status.UNAVAILABLE,
                    "This contact is no longer disclosed or available.",e.sent())
                    :new PhoneChat.Message(peer.name(),e.topic(),e.status(),e.reply(),e.sent()));
        }
        UUID token=null;
        if(authorize&&!contacts.isEmpty()){
            token=UUID.randomUUID();
            LEASES.put(viewer,new Lease(viewer.getUUID(),token,viewer.server.overworld().getGameTime(),contacts));
        }
        return new PhoneChat.View(true,contacts.stream().map(k->new PhoneChat.Contact(k.name(),"Met in person")).toList(),
                messages,token,PhoneInbox.clean(notice,PhoneChat.MAX_TEXT));
    }
    static PhoneNetwork.ChatReply send(ServerPlayer viewer,PhoneNetwork.ChatRequest request){
        CountryServer.requireThread(viewer.server);
        var lease=LEASES.get(viewer);
        if(lease==null||!lease.token().equals(request.token()))return denied(request,"Contact quote expired or already used.");
        invalidate(viewer);
        long now=viewer.server.overworld().getGameTime();
        if(!lease.actor().equals(viewer.getUUID())||now<lease.issued()||now-lease.issued()>PhoneChat.LEASE_TICKS
                ||!viewer.isAlive()||viewer.isRemoved()||viewer.isSpectator()
                ||!(SmartphoneItem.ownedBy(viewer.getMainHandItem(),viewer)||SmartphoneItem.ownedBy(viewer.getOffhandItem(),viewer))
                ||request.index()<0||request.index()>=lease.contacts().size())return denied(request,"Hold your own phone and reopen the contact list.");
        var services=SocietyServices.state(viewer.server);var saved=read(viewer);
        if(services==null||saved.isEmpty())return denied(request,"Message records unavailable.");
        var expected=lease.contacts().get(request.index());
        var state=update(viewer,services,saved.get()).state();
        String notice;
        if(!expected.equals(known(viewer,services,expected.id())))notice="Contact changed or is no longer available.";
        else{
            var next=PhoneChat.send(state,expected.id(),request.topic(),now,UUID.randomUUID());
            if(next.isPresent()){
                state=next.get();save(viewer,state);notice="Message queued. The Hunter may answer once available.";
            }else notice="Wait before messaging again; one pending message per contact and eight total.";
        }
        return new PhoneNetwork.ChatReply(request.token(),snapshot(viewer,services,state,true,notice));
    }
    private static PhoneNetwork.ChatReply denied(PhoneNetwork.ChatRequest request,String notice){
        return new PhoneNetwork.ChatReply(request.token(),PhoneChat.unavailable(notice));
    }
}
