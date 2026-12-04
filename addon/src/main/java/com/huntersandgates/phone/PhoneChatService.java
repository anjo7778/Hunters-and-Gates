package com.huntersandgates.phone;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.society.commerce.GuildOrganizationService;
import com.huntersandgates.integration.NativeHunterAccess;
import net.solocraft.guild.GuildSavedData;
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
public final class PhoneChatService {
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
    private record GuildCandidate(UUID guild,String name){}
    /** A genuine local NPC-led guild with an unfilled native recruiting target.
     * Public registration and native achievements are used; no hidden power or potential is consulted. */
    private static GuildCandidate recruitmentGuild(ServerPlayer viewer,SocietyServicesState services,UUID leader){
        if(!viewer.isAlive()||viewer.isRemoved()||viewer.isSpectator()||!NativeHunterAccess.isAwakened(viewer))return null;
        var data=SocietyServices.nativeData(viewer.server);
        var account=data.getPlayerProfile(viewer.getUUID());
        var license=services.civic().registration(viewer.getUUID());
        if(account==null||account.guildId!=null||license==null||!license.player()||license.concealed()
                ||license.status()!=CivicState.LicenseStatus.ACTIVE
                ||account.soloGateClears<=0&&account.partyGateClears<=0)return null;
        var p=data.getHunterProfile(leader);
        if(p==null||p.slrGuildId==null||p.retirementRequested||p.status==HunterLifeStatus.DEAD||p.status==HunterLifeStatus.RETIRED)return null;
        var guild=GuildSavedData.get(viewer.server.overworld()).getGuild(p.slrGuildId);
        var profile=data.getProfile(p.slrGuildId);
        if(guild==null||profile==null||guild.hunters.size()>=50||guild.hunters.size()>=Math.max(8,profile.targetRosterSize)
                ||!leader.equals(GuildOrganizationService.leaderId(viewer.server,guild.id)))return null;
        var saved=CountryServer.data(viewer.server);
        if(!saved.healthy())return null;
        var countries=saved.state();
        var citizen=countries.citizen(viewer.getUUID());var recruiter=countries.citizen(leader);
        var home=countries.guildCountry(guild.id);
        if(citizen==null||!citizen.player()||!citizen.active()||recruiter==null||recruiter.player()||!recruiter.active()
                ||home==null||home!=citizen.residence()||home!=recruiter.residence()
                ||license.country()!=home)return null;
        String name=PhoneInbox.clean(guild.name,PhoneChat.MAX_NAME);
        return name.isBlank()?null:new GuildCandidate(guild.id,name);
    }
    static PhoneChat.Answer reply(ServerPlayer viewer,SocietyServicesState services,PhoneChat.Entry e){
        var contact=known(viewer,services,e.peer());
        if(contact==null)
            return new PhoneChat.Answer(PhoneChat.Status.UNAVAILABLE,"Contact is no longer available.");
        var data=SocietyServices.nativeData(viewer.server);
        var p=data.getHunterProfile(e.peer());
        // Native duties take priority over a pending request or an accepted local meeting.
        boolean idle=p.status==HunterLifeStatus.ACTIVE&&p.injuryDaysRemaining<=0
                &&(p.operationalState==null||p.operationalState==HunterOperationalState.IDLE);
        if(e.recruitment()!=null){
            long cycle=Math.max(0,data.getSimulationCycle());
            if(e.status()==PhoneChat.Status.INVITED&&(cycle<e.recruitment().issuedCycle()||cycle>=e.recruitment().expiryCycle()))
                return new PhoneChat.Answer(PhoneChat.Status.EXPIRED,"The guild interview invitation expired.");
            var guild=recruitmentGuild(viewer,services,e.peer());
            if(guild==null||!guild.guild().equals(e.recruitment().guild()))
                return new PhoneChat.Answer(PhoneChat.Status.UNAVAILABLE,"The native guild or recruitment eligibility changed.");
            if(e.status()==PhoneChat.Status.INVITED)return null;
        }
        if(e.status()==PhoneChat.Status.SCHEDULED)
            return idle?null:new PhoneChat.Answer(PhoneChat.Status.CANCELLED,"Native duties or injury interrupted the meeting.");
        if(!idle)return null;
        if(e.topic()==PhoneChat.Topic.APPOINTMENT){
            long cycle=Math.max(0,data.getSimulationCycle());
            // The actual native conversation service records at most one accepted meeting per society day.
            if(contact.met()>=cycle)return new PhoneChat.Answer(PhoneChat.Status.UNAVAILABLE,"We already spoke this society day. Request another meeting on a later day.");
            if(!LifeService.nearbyMeetingContact(viewer,e.peer()))return null;
            return PhoneChat.meetingAccepted(viewer.server.overworld().getGameTime(),contact.met());
        }
        var person=services.life().person(e.peer());
        String answer=switch(e.topic()){
            case GREETING->"Hello. Thanks for checking in.";
            case AVAILABILITY->"I can talk now. Meet me in person to spend time together; no appointment is reserved.";
            case SERVICES->"My recorded career is "+person.career().name().replace('_',' ').toLowerCase(java.util.Locale.ROOT)
                    +". Use the native Society service to request eligible work.";
            case RECRUITMENT->"Recruitment decisions and contracts are handled through the native Guild office. No membership change is reserved here.";
            case FOLLOW_UP,APPOINTMENT,CANCEL_APPOINTMENT,GUILD_INVITATION,ACCEPT_INVITATION,DECLINE_INVITATION->throw new IllegalStateException("Topic must use its dedicated transition");
        };
        return new PhoneChat.Answer(PhoneChat.Status.ANSWERED,answer);
    }
    private static PhoneChat.Update update(ServerPlayer viewer,SocietyServicesState services,PhoneChat.State before){
        var data=SocietyServices.nativeData(viewer.server);
        long now=viewer.server.overworld().getGameTime(),cycle=Math.max(0,data.getSimulationCycle());
        var result=PhoneChat.advance(before,now,e->reply(viewer,services,e));
        var state=result.state();int delivered=result.answered();
        // Discover only the player's own recent native conversation checkpoints.
        // At most one new follow-up per day; no arbitrary private memory export.
        if(cycle>state.lastIncomingCycle()){
            for(var person:services.life().people().stream()
                    .filter(p->{long met=p.lastConversationWith(viewer.getUUID());return met>=0&&met<cycle&&cycle-met<=3;})
                    .sorted(Comparator.comparingLong((com.huntersandgates.society.life.LifeState.Person p)->p.lastConversationWith(viewer.getUUID()))
                            .reversed().thenComparing(com.huntersandgates.society.life.LifeState.Person::id)).limit(24).toList()){
                var peer=known(viewer,services,person.id());
                if(peer==null)continue;
                var p=data.getHunterProfile(peer.id());
                if(p.status!=HunterLifeStatus.ACTIVE||p.injuryDaysRemaining>0
                        ||p.operationalState!=null&&p.operationalState!=HunterOperationalState.IDLE)continue;
                var guild=recruitmentGuild(viewer,services,peer.id());
                var incoming=guild==null?PhoneChat.incoming(state,peer.id(),peer.met(),cycle,now,UUID.randomUUID()):
                        PhoneChat.incomingRecruitment(state,peer.id(),peer.met(),cycle,now,UUID.randomUUID(),guild.guild(),guild.name());
                if(incoming.isPresent()){state=incoming.get();delivered++;break;}
            }
        }
        if(!state.equals(before))save(viewer,state);
        return new PhoneChat.Update(state,delivered);
    }
    /** Called only after LifeService records an accepted physical conversation. */
    public static void recordConversation(ServerPlayer viewer,UUID peer,long cycle){
        CountryServer.requireThread(viewer.server);
        if(!viewer.hasData(PhoneProfiles.CHATS))return;
        var services=SocietyServices.state(viewer.server);
        if(services==null||known(viewer,services,peer)==null||!LifeService.nearbyMeetingContact(viewer,peer))return;
        read(viewer).ifPresent(before->{
            long now=viewer.server.overworld().getGameTime();
            var checked=PhoneChat.advance(before,now,e->reply(viewer,services,e)).state();
            var after=PhoneChat.completeAppointment(checked,peer,now,cycle).orElse(checked);
            if(!after.equals(before))save(viewer,after);
        });
    }
    static int poll(ServerPlayer viewer){
        var before=read(viewer);
        if(before.isEmpty())return 0;
        var services=SocietyServices.state(viewer.server);
        return services==null?0:update(viewer,services,before.get()).answered();
    }
    public static PhoneChat.View open(ServerPlayer viewer){
        CountryServer.requireThread(viewer.server);invalidate(viewer);
        if(!viewer.isAlive()||viewer.isRemoved()||viewer.isSpectator()
                ||!(SmartphoneItem.ownedBy(viewer.getMainHandItem(),viewer)||SmartphoneItem.ownedBy(viewer.getOffhandItem(),viewer)))
            return PhoneChat.unavailable("Hold your own smartphone to open private messages.");
        var services=SocietyServices.state(viewer.server);var before=read(viewer);
        if(services==null||before.isEmpty())return PhoneChat.unavailable("Message records unavailable; preserved saved data was not replaced.");
        return snapshot(viewer,services,update(viewer,services,before.get()).state(),true,"Known Hunters may follow up after a real conversation. Replies wait for availability. Reopen to refresh.");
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
                    :new PhoneChat.Message(peer.name(),e.topic(),e.status(),meetingText(viewer,e),e.sent()));
        }
        UUID token=null;
        if(authorize&&!contacts.isEmpty()){
            token=UUID.randomUUID();
            LEASES.put(viewer,new Lease(viewer.getUUID(),token,viewer.server.overworld().getGameTime(),contacts));
        }
        return new PhoneChat.View(true,contacts.stream().map(k->new PhoneChat.Contact(k.name(),"Met in person")).toList(),
                messages,token,PhoneInbox.clean(notice,PhoneChat.MAX_TEXT));
    }
    private static String meetingText(ServerPlayer viewer,PhoneChat.Entry entry){
        if(entry.appointment()==null){
            if(entry.status()==PhoneChat.Status.INVITED)
                return PhoneInbox.clean(entry.reply()+" Choose Accept guild interview or Decline guild interview in Contacts.",PhoneChat.MAX_TEXT);
            return entry.reply();
        }
        long now=viewer.server.overworld().getGameTime();
        long remaining=Math.max(0,entry.appointment().deadline()-now);
        return (entry.recruitment()==null?"Local meeting accepted":"Guild interview accepted")+" · "+((remaining+19)/20)
                +" active seconds left. Speak to the Hunter in person; native duties take priority. Reopen to refresh.";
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
                ||!request.topic().outgoing()||request.index()<0||request.index()>=lease.contacts().size())return denied(request,"Hold your own phone and reopen the contact list.");
        var services=SocietyServices.state(viewer.server);var saved=read(viewer);
        if(services==null||saved.isEmpty())return denied(request,"Message records unavailable.");
        var expected=lease.contacts().get(request.index());
        var state=update(viewer,services,saved.get()).state();
        String notice;
        if(!expected.equals(known(viewer,services,expected.id())))notice="Contact changed or is no longer available.";
        else if(request.topic()==PhoneChat.Topic.ACCEPT_INVITATION){
            var guild=recruitmentGuild(viewer,services,expected.id());
            long cycle=Math.max(0,SocietyServices.nativeData(viewer.server).getSimulationCycle());
            if(guild==null||!LifeService.nearbyMeetingContact(viewer,expected.id()))
                notice="Meet the available guild leader nearby before accepting an interview.";
            else{
                var next=PhoneChat.acceptInvitation(state,expected.id(),guild.guild(),cycle,now,expected.met());
                if(next.isPresent()){state=next.get();save(viewer,state);notice="Guild interview accepted. Meet in person within five active game minutes.";}
                else notice="No current eligible guild invitation. Reopen Messages.";
            }
        }else if(request.topic()==PhoneChat.Topic.DECLINE_INVITATION){
            var next=PhoneChat.declineInvitation(state,expected.id());
            if(next.isPresent()){state=next.get();save(viewer,state);notice="Guild interview declined or cancelled.";}
            else notice="No active guild interview with this Hunter.";
        }else if(request.topic()==PhoneChat.Topic.CANCEL_APPOINTMENT){
            var next=PhoneChat.cancelAppointment(state,expected.id());
            if(next.isPresent()){state=next.get();save(viewer,state);notice="Meeting cancelled.";}
            else notice="No active meeting with this Hunter.";
        }else{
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
