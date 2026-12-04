package com.huntersandgates.society.life;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.network.SocietyView;
import java.util.Objects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/** Authenticated personal academy progress, using existing recorded native clear evidence. */
public final class PlayerAcademyService {
    public record View(String target,SocietyView.PlayerAcademy card,String notice,
                       boolean canEnroll,boolean canExam,boolean canWithdraw){}
    public record Result(boolean ok,String message){}
    private record Context(PlayerAcademyProgress.Profile profile,View view,long cycle,long clears,int localCountry){}
    private PlayerAcademyService(){}

    public static View view(ServerPlayer player,SocietyServicesState state){
        return inspect(player,state).view();
    }
    private static Context inspect(ServerPlayer player,SocietyServicesState state){
        CountryServer.requireThread(player.getServer());
        var profile=state.life().playerAcademy(player.getUUID());
        long cycle=Math.max(0,SocietyServices.nativeData(player.getServer()).getSimulationCycle());
        var own=state.civic().registration(player.getUUID());
        long clears=own==null?0:own.raids();
        var saved=CountryServer.data(player.getServer());
        int local=-1;
        if(saved.healthy()&&own!=null&&own.player()&&own.status()==CivicState.LicenseStatus.ACTIVE
                &&player.isAlive()&&!player.isRemoved()&&!player.isSpectator()
                &&NativeHunterAccess.isAwakened(player)&&player.level().dimension().equals(Level.OVERWORLD)){
            var citizen=saved.state().citizen(player.getUUID());
            int place=saved.state().countryAt(player.getX(),player.getZ());
            if(citizen!=null&&citizen.active()&&citizen.residence()==own.country()&&place==own.country())local=place;
        }
        var enrollment=profile.enrollment();
        int country=enrollment==null?local:enrollment.country();
        boolean active=enrollment!=null,complete=profile.next()==null;
        boolean teacher=local>=0&&local==country&&LifeService.hasAvailablePlayerInstructor(player.getServer(),country);
        boolean disclosed=own!=null&&!own.concealed();
        boolean tracked=state.life().canTrackPlayerAcademy(player.getUUID());
        var opening=com.huntersandgates.evolution.time.CalendarPreferencesServer.opening(player.getServer(),country,
                com.huntersandgates.evolution.time.CalendarPreferences.Service.ACADEMY);
        boolean canEnroll=!active&&!complete&&tracked&&teacher&&disclosed&&opening.open()
                &&profile.enroll(country,cycle,clears)!=profile;
        boolean canExam=active&&teacher&&disclosed&&opening.open()&&profile.exam(country,cycle,clears)!=profile;
        boolean canWithdraw=active&&profile.withdraw()!=profile;
        String notice=complete?"All three practical qualifications have been earned."
                :!tracked?"The academy registry is full. Existing students and certificates are preserved."
                :local<0?"A living awakened Hunter with an active license must be in their registered region."
                :!disclosed?"Only disclosed, verified native clears count. Disclose your record before enrolling or taking the examination."
                :country!=local?"Return to the region of your enrollment to take the examination."
                :!opening.open()?opening.message()
                :!teacher?"No currently available published local instructor."
                :active&&clears<enrollment.baseline()?"The recorded clear counter is below the enrollment checkpoint. No credit is invented."
                :active&&!profile.ready(clears)?"Complete the remaining verified native gate clears since enrollment."
                :active&&!canExam?"Examination unavailable at the current checkpoint."
                :active?"Ready to take the practical examination."
                :canEnroll?"Enroll in the next practical course at the available local academy."
                :"Enrollment is unavailable at the current checkpoint.";
        var certificates=profile.certificates().stream()
                .map(c->new SocietyView.AcademicCertificate(c.country(),c.awarded())).toList();
        var card=new SocietyView.PlayerAcademy(country,active,profile.progress(clears),
                active?enrollment.started():-1,certificates);
        return new Context(profile,new View(profile.target()+"-"+country,card,notice,canEnroll,canExam,canWithdraw),cycle,clears,local);
    }
    /** Client sends only the exact visible optimistic record identity and verb, never an achievement count. */
    public static Result act(ServerPlayer player,SocietyServicesState state,String verb,String target,String value){
        var context=inspect(player,state);
        var view=context.view();
        if(!value.isEmpty()||!Objects.equals(target,view.target()))
            return new Result(false,"This academy record changed. Refresh and review the current course.");
        var before=context.profile();
        var next=switch(verb){
            case "academy_enroll" -> view.canEnroll()?before.enroll(context.localCountry(),context.cycle(),context.clears()):before;
            case "academy_exam" -> view.canExam()?before.exam(context.localCountry(),context.cycle(),context.clears()):before;
            case "academy_withdraw" -> view.canWithdraw()?before.withdraw():before;
            default -> before;
        };
        if(next==before||!state.life().storePlayerAcademy(player.getUUID(),before,next))
            return new Result(false,view.notice());
        SocietyServices.changed(player.getServer());
        return new Result(true,switch(verb){
            case "academy_enroll" -> "Enrolled in "+before.next().title()+". Existing clears do not count; no tuition or experience was charged.";
            case "academy_exam" -> "Practical examination passed. "+before.next().title()+" certificate recorded; native rank and abilities are unchanged.";
            default -> "Enrollment withdrawn. Earned certificates remain; a future course starts from the current clear counter.";
        });
    }
}
