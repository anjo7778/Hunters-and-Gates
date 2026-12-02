package com.huntersandgates.society.civic;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Competition measures actual future native raids, with no new simulation, XP, money, equipment or compulsory participation. */
final class CivicCompetitionService {
    private CivicCompetitionService(){}
    static CivicService.ContractResult request(ServerPlayer player,UUID first,UUID second){
        CountryServer.requireThread(player.getServer());
        if(!CountryServer.canEdit(player))return new CivicService.ContractResult(false,"Only the world owner may schedule public NPC challenges.",null);
        var services=SocietyServices.state(player.getServer());if(services==null)return new CivicService.ContractResult(false,"Association records are unavailable.",null);
        var data=SocietyServices.nativeData(player.getServer());
        UUID id=start(player.getServer(),data,services.civic(),first,second,Math.max(0,data.getSimulationCycle()));
        return new CivicService.ContractResult(id!=null,id==null?"Both Hunters must be willing, available, public, local and not entered in another enabled challenge.":
                "Both Hunters accepted a seven-day challenge based only on their future native raids. No reward or XP is created.",id);
    }
    static void advance(MinecraftServer server,HunterSocietySavedData data,CivicState state,long cycle){
        var services=SocietyServices.state(server);if(services==null)return;
        for(var challenge:state.competitions().challenges()){
            if(challenge.status()!=CivicCompetitionState.Status.OPEN||cycle<challenge.endsCycle())continue;
            var first=data.getHunterProfile(challenge.first());var second=data.getHunterProfile(challenge.second());
            boolean active=first!=null&&second!=null&&first.status==HunterLifeStatus.ACTIVE&&second.status==HunterLifeStatus.ACTIVE
                    &&cycle==challenge.endsCycle();
            var closed=state.competitions().finish(challenge.id(),cycle,first==null?0:first.raids,first==null?0:first.wins,
                    second==null?0:second.raids,second==null?0:second.wins,active);
            if(closed==null)continue;
            if(closed.status()==CivicCompetitionState.Status.FINISHED||closed.status()==CivicCompetitionState.Status.DRAW){
                services.life().relationshipEvent(closed.first(),closed.second(),LifeState.Activity.COMPETITION,cycle,"raid_challenge",cycle);
                UUID subject=closed.winner()==null?closed.first():closed.winner();
                boolean published = state.publish(CivicState.derived(closed.id(),"competition_result",cycle),CivicState.Topic.COMPETITION,subject,closed.country(),cycle,
                        closed.winner()==null?"A voluntary raid challenge ended in a verified draw.":"Won a voluntary challenge through recorded future raid clears.",true);
                if (published) {
                    com.huntersandgates.history.NativeChronicleRuntime.completedCompetition(server,data,state,closed.id(),cycle);
                    if (closed.firstClears() > 0 || closed.secondClears() > 0)
                        com.huntersandgates.history.NativeGuildPolitics.challenge(server,data,closed.first(),closed.second(),cycle);
                }
            }
        }
        if(!state.competitions().enabled()||cycle%7!=0)return;
        var candidates=data.allHunterProfiles().stream().filter(p->eligible(server,state,p)).filter(p->!p.canonical)
                .sorted(Comparator.comparing(p->p.hunterId)).toList();
        for(var first:candidates){
            var location=state.registration(first.hunterId);
            var second=candidates.stream().filter(p->!p.hunterId.equals(first.hunterId)&&state.registration(p.hunterId).country()==location.country()).findFirst().orElse(null);
            if(second!=null&&start(server,data,state,first.hunterId,second.hunterId,cycle)!=null)break;
        }
    }
    private static UUID start(MinecraftServer server,HunterSocietySavedData data,CivicState state,UUID firstId,UUID secondId,long cycle){
        var first=data.getHunterProfile(firstId);var second=data.getHunterProfile(secondId);
        if(firstId.equals(secondId)||!eligible(server,state,first)||!eligible(server,state,second))return null;
        var a=state.registration(firstId);var b=state.registration(secondId);if(a.country()!=b.country()||cycle>Long.MAX_VALUE-7)return null;
        if(firstId.compareTo(secondId)>0){var temp=first;first=second;second=temp;var id=firstId;firstId=secondId;secondId=id;}
        UUID id=CivicState.derived(firstId,"raid_challenge:"+secondId,cycle);
        var challenge=new CivicCompetitionState.Challenge(id,firstId,secondId,a.country(),cycle,cycle+7,
                first.raids,first.wins,second.raids,second.wins,CivicCompetitionState.Status.OPEN,0,0,null,-1);
        if(!state.competitions().start(challenge))return null;
        SocietyServices.changed(server);return id;
    }
    private static boolean eligible(MinecraftServer server,CivicState state,SocietyHunterProfile profile){
        if(profile==null||!state.competitions().enabled()||profile.hunterId==null||profile.status!=HunterLifeStatus.ACTIVE
                ||!profile.isAvailable()||!profile.isOperationallyIdle()||profile.ambition<65||profile.discipline<50
                ||profile.raids<0||profile.wins<0||profile.wins>profile.raids||state.competitions().entered(profile.hunterId))return false;
        var registration=state.registration(profile.hunterId);
        return registration!=null&&!registration.concealed()&&registration.status()==CivicState.LicenseStatus.ACTIVE;
    }
    static List<CivicService.CompetitionView> views(CivicState state){
        return state.competitions().challenges().stream().map(c->new CivicService.CompetitionView(c.id(),c.country(),name(state,c.first()),name(state,c.second()),
                c.status().name(),c.endsCycle(),c.firstClears(),c.secondClears(),c.winner()==null?"":name(state,c.winner()))).toList();
    }
    private static String name(CivicState state,UUID id){var p=state.registration(id);return p==null||p.concealed()?"Anonymous Hunter":p.name();}
}
