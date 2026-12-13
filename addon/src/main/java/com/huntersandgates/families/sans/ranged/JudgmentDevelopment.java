package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.citylife.TrainingService;
import com.huntersandgates.families.sans.JudgmentTrialRules.Stage;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.progression.MasteryChallenge;
import com.huntersandgates.progression.MasteryEvidence;
import com.huntersandgates.progression.PowerProgression;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import static com.huntersandgates.progression.MasteryEvidence.Kind.*;

/** Outcome evidence enters the existing six-step family portfolio. Later
 * achievements are distinct, receipt-bound world records, never XP or trial bits. */
public final class JudgmentDevelopment {
    private JudgmentDevelopment() {}
    private static final StackWalker CALLER=StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private static final Set<MasteryEvidence.Kind> USEFUL=Set.of(HIT,BEAM,CONTROL,DODGE,TELEPORT,CHAIN,DOMAIN,SUMMON_ASSIST);
    static final List<MasteryChallenge> NATURAL=List.of(
            milestone("judgment_contact",PowerMastery.INTERMEDIATE,4,3,2,false),
            milestone("judgment_practice",PowerMastery.ADVANCED,8,6,3,false),
            milestone("judgment_rotation",PowerMastery.EXPERT,6,5,3,true),
            milestone("judgment_pressure",PowerMastery.MASTER,16,12,6,false),
            milestone("judgment_synergy",PowerMastery.TRANSCENDENT,12,10,6,true));
    private static MasteryChallenge milestone(String id,PowerMastery stage,int outcomes,int targets,int encounters,boolean combined) {
        return new MasteryChallenge(id,stage,USEFUL,Set.of(),outcomes,targets,encounters,20,.25,false,
                combined?Set.of(MasteryEvidence.Tactic.COMBINATION):Set.of());
    }
    private static boolean real(ServerPlayer p,LivingEntity target) {
        return target instanceof Mob mob && mob instanceof Enemy && !mob.isNoAi() && mob.level()==p.level()
                && !p.isCreative() && !p.isInvulnerable() && !TrainingService.active(p)
                && !target.getPersistentData().getBoolean(TrainingService.SIMULATION)
                && !target.getPersistentData().getBoolean("huntersgates_mastery_farm")
                && !target.getPersistentData().contains("huntersgates_summoner")
                && !RangedJobTrial.isTrialEntity(target) && !net.solocraft.api.HunterMana.isFree(p);
    }
    // Existing shared overloads accept a String source for older profiles.
    // A caller replaying those observations cannot stand in for a paid producer.
    private static boolean producer(MasteryEvidence.Kind kind) {
        var caller=CALLER.walk(frames->frames.map(StackWalker.StackFrame::getDeclaringClass)
                .dropWhile(c->c==JudgmentDevelopment.class||c==com.huntersandgates.progression.PowerMasteryEvents.class)
                .findFirst().orElse(null));
        return switch(kind){
            case DODGE -> caller==RangedShortcutController.class;
            case TELEPORT -> caller==com.huntersandgates.platform.PowerTargets.class;
            case CONTROL -> caller==RangedGravityController.class || caller==FamilyExecution.class;
            default -> caller==FamilyExecution.class;
        };
    }
    // After the outcome threshold reserve evidence space for missing opponents
    // and encounters. A single long Gate must not fill the 64-event record.
    static boolean advances(MasteryChallenge goal,com.huntersandgates.progression.ChallengeProgress progress,MasteryEvidence event) {
        return progress==null || progress.outcomes()<goal.outcomes()
                || progress.targets().size()<goal.distinctTargets() && !progress.targets().contains(event.targetId())
                || progress.encounters().size()<goal.distinctEncounters() && !progress.encounters().contains(event.encounterId());
    }
    public static boolean observe(ServerPlayer p,LivingEntity target,MasteryEvidence event) {
        if (CALLER.getCallerClass()!=com.huntersandgates.progression.PowerMasteryEvents.class
                || !JudgmentAwakening.awakened(p) || !real(p,target) || !event.hostile() || event.training()
                || event.temporary() || !event.targetId().equals(target.getUUID())
                || event.tick()!=p.server.overworld().getGameTime() || !USEFUL.contains(event.kind())
                || RangedLegacyRoutes.route(event.abilityId()).isEmpty() || !producer(event.kind())) return false;
        var before=PowerProgression.earned(p,"sans");
        if(before.ordinal()>=NATURAL.size())return true;
        var goal=NATURAL.get(before.ordinal());
        var progress=PowerProgression.get(p).orElseThrow().families().get("sans").evidence().get(goal.id());
        if(!advances(goal,progress,event))return true;
        if(PowerProgression.observe(p,"sans",NATURAL,event)){
            var after=PowerProgression.earned(p,"sans");
            if(after.ordinal()==before.ordinal()+1){
                PowerPolicyServer.judgmentWitness(p,new Witness(p,"mastery_"+after.ordinal(),event.eventId()));
                p.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                        "Judgment mastery · "+after+" · "+current(p).blasterPoints+" shared Gaster points"));
            }
        }
        return true;
    }
    public static final class Witness {
        private ServerPlayer owner;
        private final String kind;
        private final UUID source;
        private Witness(ServerPlayer owner,String kind,UUID source){this.owner=owner;this.kind=kind;this.source=source;}
        public String kind(){return kind;}
        public UUID source(){return source;}
        public boolean consume(ServerPlayer p){
            if(owner!=p || !JudgmentAwakening.awakened(p))return false;
            owner=null;return true;
        }
    }
    static void contact(ServerPlayer p,LivingEntity target,FamilyExecution.PaidDamage hit,boolean gainedKarma) {
        if(CALLER.getCallerClass()!=RangedKarma.class||!JudgmentAwakening.awakened(p)||!real(p,target)||!hit.current()||hit.originalTarget()!=target
                ||hit.actor()!=p||!hit.karmaHostileBeforeDamage())return;
        UUID id=target.getUUID();
        if(gainedKarma)PowerPolicyServer.judgmentWitness(p,new Witness(p,"karma",id));
        // A paid lethal contact can finish a boss with an already full mark meter.
        // Its victory is distinct from a new mark and deduplicated by the original body.
        if(target.isDeadOrDying() && target.getHealth()<=0 && target.getKillCredit()==p
                && Float.isFinite(target.getMaxHealth()) && target.getMaxHealth()>=ELITE_HEALTH)
            PowerPolicyServer.judgmentWitness(p,new Witness(p,target.getMaxHealth()>=APEX_HEALTH?"apex":"elite",id));
    }
    // The pinned Society career owner handles ranks 1 through 9, including
    // EX and GOD. Reject invalid raw inputs even if Society clamps them.
    private static final int FIRST_DIFFICULT_RANK=4; // B in the native 1-based scale
    private static final int ELITE_HEALTH=100,APEX_HEALTH=500;
    static boolean eligibleGateRank(int rank,boolean red) {
        return rank>=1 && rank<=9 && (red || rank>=FIRST_DIFFICULT_RANK);
    }
    /** Invoked by the native career owner only after its actual count increased. */
    public static void cleared(ServerPlayer p,UUID gate,int rank,boolean red) {
        // The RETURN injection runs in the actual native career class. A copied
        // gate UUID, including a command or test call, is never an award.
        if(!CALLER.getCallerClass().getName().equals("com.nexshey.huntersociety.ranker.RankerCareerManager")
                || gate==null || !JudgmentAwakening.awakened(p) || p.isCreative() || TrainingService.active(p)
                || !eligibleGateRank(rank,red) || net.solocraft.api.HunterMana.isFree(p))return;
        PowerPolicyServer.judgmentWitness(p,new Witness(p,"gates",gate));
    }
    // At the largest permitted ceiling the square-root curve needs 192
    // extra units, or 210 lifetime Gates and 70 apex victories in total.
    // Store only the distinct receipts that can still influence an award.
    static int historyLimit(String kind) {
        return PowerPolicyServer.judgmentHistoryLimit(kind);
    }
    private static int count(CompoundTag history,String kind,UUID receipt) {
        var rows=history.getCompound(kind);
        if(rows.size()>historyLimit(kind))return 0;
        int total=0;
        for(String key:rows.getAllKeys())if(rows.hasUUID(key)&&receipt.equals(rows.getUUID(key)))total++;
        return total;
    }
    record Record(int marks,int gates,int victories,int apex) {}
    static Record history(ServerPlayer p) {
        var row=PowerPolicyServer.judgmentHistory(p);
        UUID token=PowerPolicyServer.judgmentReceipt(p);
        int apex=count(row,"apex",token);
        return new Record(count(row,"karma",token),count(row,"gates",token),count(row,"elite",token)+apex,apex);
    }
    // These are the same cumulative requirements used by the private readout.
    private static final int REQUIRED_MARKS=16;
    private record Goal(String name,int gates,int victories,int apex,RangedDevelopmentLimits tier) {
        boolean reached(Record h){
            return h.marks>=REQUIRED_MARKS && h.gates>=gates && h.victories>=victories && h.apex>=apex;
        }
    }
    private static final List<Goal> GOALS=List.of(
            new Goal("Partial Authority",2,3,0,RangedDevelopmentLimits.PARTIAL_AUTHORITY),
            new Goal("Complete Authority",5,8,1,RangedDevelopmentLimits.COMPLETE_AUTHORITY),
            new Goal("Transcendence",10,16,3,RangedDevelopmentLimits.TRANSCENDENT),
            new Goal("Divine",18,24,6,RangedDevelopmentLimits.DIVINE));
    private static final Goal GOD=new Goal("God of Judgment",30,40,12,RangedDevelopmentLimits.DIVINE);
    static RangedDevelopmentLimits earned(PowerMastery mastery,Record h) {
        var tier=RangedBaselineDevelopment.fromMastery(mastery);
        if(mastery==PowerMastery.TRANSCENDENT)for(var goal:GOALS){
            if(!goal.reached(h))break;
            tier=goal.tier;
        }
        return tier;
    }
    // A compact record of the actual events that supported a first payout.
    // This never authorizes progression. The caller must also recheck the
    // live portfolio, native owner, world, System and current qualification.
    public static CompoundTag rewardEvidence(RangedDevelopmentLimits tier, UUID receipt, CompoundTag history) {
        var goal=GOALS.stream().filter(g->g.tier==tier && tier!=RangedDevelopmentLimits.TRANSCENDENT)
                .findFirst().orElse(null);
        if(goal==null || receipt==null || history==null)return null;
        var proof=new CompoundTag();
        for(int i=1;i<=NATURAL.size();i++)
            if(!retain(proof,history,receipt,"mastery_"+i,1))return null;
        int apex=Math.min(goal.victories,count(history,"apex",receipt));
        if(apex<goal.apex || !retain(proof,history,receipt,"karma",REQUIRED_MARKS)
                || !retain(proof,history,receipt,"gates",goal.gates)
                || !retain(proof,history,receipt,"apex",apex)
                || !retain(proof,history,receipt,"elite",goal.victories-apex))return null;
        var victories=proof.getCompound("apex").getAllKeys();
        if(!java.util.Collections.disjoint(victories,proof.getCompound("elite").getAllKeys()))return null;
        return proof;
    }
    private static boolean retain(CompoundTag proof,CompoundTag history,UUID receipt,String kind,int quantity) {
        if(quantity==0)return true;
        var rows=history.getCompound(kind);
        if(rows.size()>historyLimit(kind)||rows.size()<quantity)return false;
        var selected=new CompoundTag();
        for(String key:new java.util.TreeSet<>(rows.getAllKeys())){
            if(!rows.hasUUID(key)||!receipt.equals(rows.getUUID(key)))return false;
            try {
                var id=UUID.fromString(key);
                if(!key.equals(id.toString())||id.equals(receipt)||id.equals(new UUID(0,0)))return false;
            } catch(IllegalArgumentException malformed){return false;}
            selected.putUUID(key,receipt);
            if(selected.size()==quantity)break;
        }
        proof.put(kind,selected);
        return true;
    }

    static String objective(PowerMastery mastery,com.huntersandgates.progression.ChallengeProgress progress,Record h){
        if(mastery.ordinal()<NATURAL.size()){
            var goal=NATURAL.get(mastery.ordinal());
            return "Next · "+goal.unlocks()+" · "+progress.outcomes()+"/"+goal.outcomes()+" outcomes · "
                    +progress.targets().size()+"/"+goal.distinctTargets()+" opponents · "
                    +progress.encounters().size()+"/"+goal.distinctEncounters()+" encounters"
                    +(goal.tactics().contains(MasteryEvidence.Tactic.COMBINATION)
                        ?". Combine different abilities against active enemies.":". Use your abilities against active enemies.");
        }
        var next=GOALS.stream().filter(goal->!goal.reached(h)).findFirst().orElse(GOD);
        if(next.reached(h))return "God of Judgment earned.";
        return "Next · "+next.name+" · "+h.marks+"/"+REQUIRED_MARKS+" Karma targets · "+h.gates+"/"+next.gates+" difficult Gates · "
                +h.victories+"/"+next.victories+" exceptional victories"
                +(next.apex>0?" including "+h.apex+"/"+next.apex+" apex":"")
                +". Clear B-rank or higher Gates or any Red Gate for career credit. "
                +"Finish distinct hostiles with a paid Judgment hit ("+ELITE_HEALTH+"+ max HP"
                +(next.apex>0?", "+APEX_HEALTH+"+ for apex":"")+").";
    }
    static String progressionHint(boolean system){
        return system
                ?"Earn Authority through combat and Gate clears. Eligible stage XP pays once. Igris is optional."
                :"Combat and Gate clears advance Judgment now. Authority XP requires System awakening. Igris is optional.";
    }
    public static List<String> status(ServerPlayer p){
        if(!JudgmentAwakening.awakened(p))return List.of();
        var family=PowerProgression.get(p).orElseThrow().families().get("sans");
        var mastery=family.earned();
        var tier=current(p);
        var progress=com.huntersandgates.progression.ChallengeProgress.EMPTY;
        if(mastery.ordinal()<NATURAL.size())progress=family.evidence().getOrDefault(NATURAL.get(mastery.ordinal()).id(),progress);
        return List.of("Judgment · "+title(p).name().replace('_',' ')+" · "+mastery+" mastery · "+tier.blasterPoints+" base Gaster points",
                objective(mastery,progress,history(p)),
                "Output · "+JudgmentControl.mode(p)+" · /hunterjudgment output <concealed|restrained|automatic|unrestricted>",
                progressionHint(com.huntersandgates.integration.NativeHunterAccess.isSystemPlayer(p)));
    }
    public static RangedDevelopmentLimits current(ServerPlayer p) {
        var mastery=PowerProgression.earned(p,"sans");
        if(mastery==PowerMastery.BEGINNER || !JudgmentAwakening.awakened(p))
            return RangedBaselineDevelopment.fromMastery(mastery);
        // A copied portfolio, a trial label or a world record without the
        // original completed family outcomes cannot advance natural mastery.
        var progress=PowerProgression.get(p).orElseThrow().families().get("sans");
        var row=PowerPolicyServer.judgmentHistory(p);
        var token=PowerPolicyServer.judgmentReceipt(p);
        for(int i=0;i<mastery.ordinal();i++)
            if(!progress.completed().contains(NATURAL.get(i).id())||count(row,"mastery_"+(i+1),token)!=1)
                return RangedBaselineDevelopment.fromMastery(PowerMastery.values()[i]);
        return mastery==PowerMastery.TRANSCENDENT?earned(mastery,history(p)):RangedBaselineDevelopment.fromMastery(mastery);
    }
    /** Read-only projection for the shared pilot. It cannot be constructed
     * from a level, an identity label or a legacy trial completion. */
    public static final class Qualification {
        private final ServerPlayer owner;
        private final UUID receipt;
        private final RangedDevelopmentLimits tier;
        private final Stage title;
        private Qualification(ServerPlayer p){
            owner=p;receipt=PowerPolicyServer.judgmentReceipt(p);
            tier=JudgmentDevelopment.current(p);title=JudgmentDevelopment.title(p);
        }
        public RangedDevelopmentLimits tier(){return tier;}
        public Stage title(){return title;}
        public boolean current(ServerPlayer p){
            return p==owner && JudgmentAwakening.awakened(p) && !p.getAbilities().instabuild
                    && receipt.equals(PowerPolicyServer.judgmentReceipt(p))
                    && tier==JudgmentDevelopment.current(p) && title==JudgmentDevelopment.title(p);
        }
    }
    public static java.util.Optional<Qualification> qualification(ServerPlayer p){
        if(!JudgmentAwakening.awakened(p)||p.getAbilities().instabuild)return java.util.Optional.empty();
        return java.util.Optional.of(new Qualification(p));
    }
    public static Stage title(ServerPlayer p) {
        if(!JudgmentAwakening.awakened(p))return Stage.UNCLAIMED;
        return switch(current(p)){
            case BEGINNER,INTERMEDIATE,ADVANCED,MASTER->Stage.SOUL_WARDEN;
            case MONARCH,PARTIAL_AUTHORITY->Stage.SOVEREIGN_OF_JUDGMENT;
            case COMPLETE_AUTHORITY,TRANSCENDENT->Stage.ABSOLUTE_JUDGMENT;
            case DIVINE->divineTitle(history(p));
        };
    }
    static Stage divineTitle(Record h) {
        return GOD.reached(h)?Stage.GOD_OF_JUDGMENT:Stage.ABSOLUTE_JUDGMENT;
    }
    static int beyond(int gates,int apex,int limit){
        int extra=Math.max(0,Math.min(gates-18,(apex-6)*3));
        return Math.min(Math.clamp(limit,48,72),48+(int)Math.sqrt(3.0*extra));
    }
}
