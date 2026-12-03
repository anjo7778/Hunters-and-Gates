package com.huntersandgates.test.client;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.LifeService;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.life.PlayerAcademyProgress;
import com.huntersandgates.society.life.PlayerAcademyService;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.ranker.RankerCareerManager;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Disposable local examiner and native-clear test seam; enrollment/exams only use real UI packets. */
public final class NativePlayerAcademyClientProbe {
    private static WorldMoneyClientWitness money;
    private static final Map<String,Object> evidence=new LinkedHashMap<>();
    private static final List<Map<String,Object>> courses=new ArrayList<>();
    private static final Map<BlockPos,BlockState> platform=new LinkedHashMap<>();
    private static UUID student,teacher,guild;
    private static int country,nationality,residence,city;
    private static Vec3 position,previous;
    private static float yaw,pitch;
    private static PlayerAcademyProgress.Profile expected,saved;
    private static long courseBaseline,courseNativeBaseline,examWallet,examNative,examCivic,savedNative,savedCivic;
    private static String examRank;
    private static List<String> examSkills=List.of();
    private static Map<String,Object> current;
    private NativePlayerAcademyClientProbe(){}
    public static Map<String,Object> evidence(){return Map.copyOf(evidence);}
    public static Vec3 position(){return position;}
    public static Vec3 returnPosition(){return previous;}

    public static void prepare(ServerPlayer player){
        money = new WorldMoneyClientWitness(player, evidence);
        require(student==null&&CountryServer.canEdit(player),"Personal academy fixture needs its fresh isolated integrated owner");
        var services=SocietyServices.state(player.server);var countries=CountryServer.data(player.server);
        require(services!=null&&countries.healthy()&&player.level().dimension().equals(Level.OVERWORLD)
                &&player.isAlive()&&!player.isCreative()&&!player.isSpectator()&&NativeHunterAccess.isAwakened(player),
                "Personal academy requires the existing living awakened survival player");
        var citizen=countries.state().citizen(player.getUUID());var registration=services.civic().registration(player.getUUID());
        require(citizen!=null&&citizen.active()&&registration!=null&&registration.player()
                &&registration.status()==CivicState.LicenseStatus.ACTIVE&&!registration.concealed()
                &&citizen.residence()==registration.country(),"Actual Association registration must match existing residence");
        expected=services.life().playerAcademy(player.getUUID());
        require(expected.equals(PlayerAcademyProgress.Profile.EMPTY),"Positive academy journey must start after the untouched empty reader");
        student=player.getUUID();country=registration.country();nationality=citizen.nationality();residence=citizen.residence();city=citizen.city();guild=citizen.guild();
        previous=player.position();yaw=player.getYRot();pitch=player.getXRot();
        var bounds=countries.state().country(country).bounds();
        BlockPos pad=new BlockPos(bounds.minX()+96,81,bounds.minZ()+96);
        require(bounds.containsFootprint(pad.getX(),pad.getZ(),4),"Exam fixture must be inside the student's existing licensed region");
        var level=player.serverLevel();
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)for(int y=-1;y<=2;y++){
            BlockPos block=pad.offset(x,y,z);level.getChunkAt(block);
            var before=level.getBlockState(block);
            require(level.getBlockEntity(block)==null,"Disposable examiner platform must not replace a block entity");
            platform.put(block,before);level.setBlockAndUpdate(block,y==-1?Blocks.SMOOTH_STONE.defaultBlockState():Blocks.AIR.defaultBlockState());
        }
        position=Vec3.atBottomCenterOf(pad);
        player.connection.teleport(position.x,position.y,position.z,0,0);player.setDeltaMovement(Vec3.ZERO);player.fallDistance=0;
        long cycle=Math.max(0,SocietyServices.nativeData(player.server).getSimulationCycle());
        var instructor=new SocietyHunterProfile(UUID.randomUUID(),null,"Personal course UI examiner","E","Fighter");
        instructor.level=90;instructor.potential=50;instructor.awakeningPower=100;instructor.powerCeiling=500;
        instructor.discipline=0;instructor.marketGold=0;instructor.combatFatigue=0;
        instructor.status=HunterLifeStatus.ACTIVE;instructor.operationalState=HunterOperationalState.IDLE;instructor.injuryDaysRemaining=0;
        instructor.markIndependent();HunterProgressionRules.recalculatePower(instructor);
        SocietyServices.nativeData(player.server).putHunterProfile(instructor);teacher=instructor.hunterId;
        var instructorCitizen=countries.state().enroll(teacher,false,instructor.country,position.x,position.z,true,null,cycle);
        require(instructorCitizen.residence()==country,"Examiner must actually reside in the licensed region");
        services.life().enroll(teacher,LifeState.Career.INSTRUCTOR,LifeState.Specialty.FRONTLINE,"Teach",false,25,true,
                cycle,instructor.trainingSessions,instructor.raids);
        services.life().observe(teacher,cycle,instructor.trainingSessions,instructor.raids,true,false,country,LifeState.Routine.AVAILABLE);
        services.civic().observe(teacher,false,instructor.name,country,"E",CivicState.LicenseStatus.ACTIVE,cycle);
        services.life().registerInstructor(teacher);countries.setDirty();SocietyServices.changed(player.server);
        require(LifeService.hasAvailablePlayerInstructor(player.server,country)&&!instructor.isAvailable(),
                "The real published examiner must teach while remaining excluded from combat scheduling");
        long historicalBefore=civicClears(player),nativeBefore=nativeClears(player);
        RankerCareerManager.recordGateClear(player,UUID.randomUUID(),1,false,true);
        require(civicClears(player)==historicalBefore+1&&nativeClears(player)==nativeBefore+1,
                "Pre-enrollment history must come from the actual native clear recorder");
        require(PlayerAcademyService.view(player,services).canEnroll(),"Local examiner must enable real personal enrollment: "+PlayerAcademyService.view(player,services).notice());
        courseBaseline=civicClears(player);courseNativeBaseline=nativeClears(player);
        evidence.put("fixture","Disposable supported pad and published local examiner in the existing licensed residence. The real native clear recorder supplies 1 historical and 9 new clear events; this is not a gate-combat playthrough. Enrollment and examinations use authenticated client review widgets; certificates are never assigned by this probe.");
        evidence.put("country",country);evidence.put("nationality",nationality);evidence.put("residence",residence);
        evidence.put("student_uuid",student.toString());evidence.put("teacher_uuid",teacher.toString());
        evidence.put("historical_civic_before",historicalBefore);evidence.put("historical_civic_after",courseBaseline);
        evidence.put("historical_native_before",nativeBefore);evidence.put("historical_native_after",courseNativeBaseline);
        evidence.put("teacher_noncombat",true);
        identity(player);
    }

    /** Called after the corresponding authenticated enrollment packet has been acknowledged. */
    public static void enrolled(ServerPlayer player,int index){
        var course=course(index);var profile=profile(player);var enrollment=profile.enrollment();
        require(courses.size()==index&&profile.certificates().size()==index&&profile.next()==course&&enrollment!=null
                &&profile.revision()==2L*index+1&&enrollment.country()==country&&enrollment.baseline()==courseBaseline
                &&profile.progress(civicClears(player))==0&&nativeClears(player)==courseNativeBaseline,
                "Actual course enrollment must use the current native checkpoint and ignore earlier clears");
        var view=PlayerAcademyService.view(player,SocietyServices.state(player.server));
        require(!view.canExam()&&view.canWithdraw(),"Zero-progress enrollment must not offer an examination");
        current=new LinkedHashMap<>();current.put("course",course.name());current.put("required",course.clears());
        current.put("baseline",enrollment.baseline());current.put("started",enrollment.started());
        current.put("enrollment_revision",profile.revision());current.put("enrolled_progress",0);current.put("enrollment_packet",true);
        expected=profile;identity(player);
    }

    /** Exercise the real recorder seam; do not fabricate academy progress, certificates or a combat claim. */
    public static void recordClears(ServerPlayer player,int index){
        var course=course(index);require(current!=null&&profile(player).equals(expected),"Course must first be enrolled through its UI");
        long civicBefore=civicClears(player),nativeBefore=nativeClears(player);
        for(int clear=0;clear<course.clears();clear++)RankerCareerManager.recordGateClear(player,UUID.randomUUID(),1,false,true);
        long civicAfter=civicClears(player),nativeAfter=nativeClears(player);
        require(civicBefore==courseBaseline&&civicAfter==civicBefore+course.clears()&&nativeAfter==nativeBefore+course.clears()
                &&profile(player).equals(expected),"Only real new native clears may supply exam evidence; the recorder must not award a certificate");
        var view=PlayerAcademyService.view(player,SocietyServices.state(player.server));
        require(view.card().progress()==course.clears()&&view.card().required()==course.clears()&&view.canExam(),
                "The actual newly recorded native clears must unlock the examination: "+view.notice());
        current.put("civic_before",civicBefore);current.put("civic_after",civicAfter);
        current.put("native_before",nativeBefore);current.put("native_after",nativeAfter);
        current.put("recorded_clears",civicAfter-civicBefore);current.put("ready_for_exam",true);
        examWallet=money.balance(player);examRank=NativeHunterAccess.rank(player);examSkills=List.copyOf(NativeHunterAccess.learned(player));
        examNative=nativeAfter;examCivic=civicAfter;identity(player);
    }

    /** Cancelling the actual first exam review must not mutate either native state or the academy ledger. */
    public static void cancelledReview(ServerPlayer player){
        require(profile(player).equals(expected),"Cancelling the examination review changed academy progress");
        unchangedRewards(player);evidence.put("review_cancelled_without_award",true);
    }

    /** Called only after the UI examination receipt; requires exactly one earned sequential certificate. */
    public static void examined(ServerPlayer player,int index){
        var course=course(index);var profile=profile(player);
        require(profile.enrollment()==null&&profile.certificates().size()==index+1&&profile.revision()==2L*(index+1)
                &&profile.certificates().subList(0,index).equals(expected.certificates()),"Exam packet must record exactly one sequential certificate");
        var certificate=profile.certificates().get(index);
        require(certificate.course()==course&&certificate.country()==country&&certificate.baseline()==courseBaseline
                &&certificate.verifiedClears()==examCivic&&certificate.started()==expected.enrollment().started()
                &&certificate.awarded()>=certificate.started(),"Certificate must retain the actual enrolled native evidence and region");
        unchangedRewards(player);
        current.put("certificate_count",profile.certificates().size());current.put("certificate_revision",profile.revision());
        current.put("awarded",certificate.awarded());current.put("verified_clears",certificate.verifiedClears());
        current.put("wallet_before_exam",examWallet);current.put("wallet_after_exam",money.balance(player));
        current.put("rank_before_exam",examRank);current.put("rank_after_exam",NativeHunterAccess.rank(player));
        current.put("native_after_exam",nativeClears(player));current.put("civic_after_exam",civicClears(player));
        current.put("learned_skills_unchanged",true);current.put("exam_packet",true);current.put("no_exam_rewards",true);
        courses.add(Map.copyOf(current));evidence.put("courses",List.copyOf(courses));current=null;
        expected=profile;courseBaseline=examCivic;courseNativeBaseline=examNative;identity(player);
    }

    public static void restorePosition(ServerPlayer player){
        require(courses.size()==3&&profile(player).equals(expected)&&expected.enrollment()==null
                &&expected.certificates().size()==3,"All three real UI examinations must finish before leaving the fixture");
        identity(player);
        player.connection.teleport(previous.x,previous.y,previous.z,yaw,pitch);player.setDeltaMovement(Vec3.ZERO);player.fallDistance=0;
        for(var entry:platform.entrySet())player.serverLevel().setBlockAndUpdate(entry.getKey(),entry.getValue());platform.clear();
        require(player.position().distanceToSqr(previous)<1.0e-9,"Examiner walkthrough must restore its original player position");
        evidence.put("position_restored",true);evidence.put("citizenship_preserved",true);
        evidence.put("certificates",expected.certificates().stream().map(c->Map.<String,Object>of("course",c.course().name(),
                "country",c.country(),"started",c.started(),"awarded",c.awarded(),"baseline",c.baseline(),"verified_clears",c.verifiedClears())).toList());
        SocietyServices.changed(player.server);
    }

    public static void beforeSave(ServerPlayer player){
        require(Boolean.TRUE.equals(evidence.get("position_restored"))&&profile(player).equals(expected),"Completed courses must remain unchanged before actual world closure");
        saved=profile(player);savedNative=nativeClears(player);savedCivic=civicClears(player);
        evidence.put("saved_revision",saved.revision());evidence.put("saved_native_clears",savedNative);evidence.put("saved_civic_clears",savedCivic);
        SocietyServices.changed(player.server);
    }

    public static void afterReconnect(ServerPlayer player){
        money.afterRejoin(player);
        require(saved!=null&&student.equals(player.getUUID())&&profile(player).equals(saved)
                &&saved.certificates().size()==3&&saved.enrollment()==null&&nativeClears(player)==savedNative&&civicClears(player)==savedCivic,
                "Actual world close and rejoin must preserve all three certificates and native evidence without duplication");
        var citizen=CountryServer.data(player.server).state().citizen(player.getUUID());
        require(citizen!=null&&citizen.nationality()==nationality&&citizen.residence()==residence&&citizen.city()==city,
                "Academy save/rejoin must preserve existing citizenship");
        evidence.put("rejoined_revision",profile(player).revision());evidence.put("rejoined_certificate_count",profile(player).certificates().size());
        evidence.put("rejoined_native_clears",nativeClears(player));evidence.put("rejoined_civic_clears",civicClears(player));
        evidence.put("save_rejoin_verified",true);
    }

    private static PlayerAcademyProgress.Course course(int index){
        require(index>=0&&index<3,"Invalid test course index");return PlayerAcademyProgress.Course.values()[index];
    }
    private static PlayerAcademyProgress.Profile profile(ServerPlayer player){return SocietyServices.state(player.server).life().playerAcademy(player.getUUID());}
    private static long civicClears(ServerPlayer player){return SocietyServices.state(player.server).civic().registration(player.getUUID()).raids();}
    private static long nativeClears(ServerPlayer player){
        var profile=SocietyServices.nativeData(player.server).getPlayerProfile(player.getUUID());
        return profile==null?0:profile.soloGateClears+profile.partyGateClears;
    }
    private static void unchangedRewards(ServerPlayer player){
        require(money.balance(player)==examWallet&&Objects.equals(NativeHunterAccess.rank(player),examRank)
                &&NativeHunterAccess.learned(player).equals(examSkills)&&nativeClears(player)==examNative&&civicClears(player)==examCivic,
                "An examination must not change the public Credits account, rank, abilities or earned clear counters");
    }
    private static void identity(ServerPlayer player){
        var citizen=CountryServer.data(player.server).state().citizen(player.getUUID());
        require(student.equals(player.getUUID())&&citizen!=null&&citizen.nationality()==nationality&&citizen.residence()==residence
                &&citizen.city()==city&&Objects.equals(citizen.guild(),guild),"Personal academy may not rewrite citizenship or guild membership");
    }
    private static void require(boolean pass,String message){if(!pass)throw new IllegalStateException(message);}
}
