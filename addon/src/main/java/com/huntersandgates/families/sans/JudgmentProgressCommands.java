package com.huntersandgates.families.sans;

import com.huntersandgates.families.sans.ranged.JudgmentControl;
import com.huntersandgates.families.sans.ranged.JudgmentAwakening;
import com.huntersandgates.families.sans.ranged.RangedAscensionTrials;
import com.huntersandgates.families.sans.ranged.RangedCompletionAchievements;
import com.huntersandgates.families.sans.ranged.RangedEarnedDevelopment;
import com.huntersandgates.families.sans.ranged.RangedJobTrial;
import com.huntersandgates.families.sans.ranged.RangedLastJudgmentTrial;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.progression.ChallengeProgress;
import com.huntersandgates.progression.PowerProgression;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Owner trial admission and readout. Certificates cannot directly assign a native job or resource. */
public final class JudgmentProgressCommands {
    private JudgmentProgressCommands(){}
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        var output=Commands.literal("output").requires(source->source.getEntity() instanceof net.minecraft.server.level.ServerPlayer p
                &&JudgmentAwakening.awakened(p)&&!p.isCreative());
        for(var mode:JudgmentControl.Mode.values())
            output.then(Commands.literal(mode.name().toLowerCase(java.util.Locale.ROOT))
                    .executes(c->JudgmentControl.select(c.getSource().getPlayerOrException(),mode)));
        event.getDispatcher().register(Commands.literal("hunterjudgment")
                .then(output)
                .then(Commands.literal("reveal").requires(source->source.getEntity() instanceof net.minecraft.server.level.ServerPlayer p
                        &&JudgmentAwakening.awakened(p)&&!p.isCreative())
                        .executes(c->{
                            c.getSource().getPlayerOrException().sendSystemMessage(Component.literal(
                                    "Nearby witnesses can remember your current identity. To reveal it permanently, use /hunterjudgment reveal confirm."));
                            return 0;
                        })
                        .then(Commands.literal("confirm").executes(c->JudgmentControl.reveal(c.getSource().getPlayerOrException()))))
                .executes(c->status(c.getSource()))
                .then(Commands.literal("status").executes(c->status(c.getSource())))
                .then(Commands.literal("trials").requires(JudgmentProgressCommands::mayEnter).executes(c->trials(c.getSource())))
                .then(Commands.literal("enter").requires(JudgmentProgressCommands::mayEnter).executes(c->enter(c.getSource()))
                        .then(Commands.literal("job").executes(c->enter(c.getSource(),JudgmentTrialProgress.Trial.JOB_CHANGE)))
                        .then(Commands.literal("last_judgment").executes(c->lastJudgment(c.getSource())))
                        .then(Commands.literal("beyond_sovereign").executes(c->ascension(c.getSource(),com.huntersandgates.policy.JudgmentAscension.Kind.BEYOND_SOVEREIGN)))
                        .then(Commands.literal("divine").executes(c->ascension(c.getSource(),com.huntersandgates.policy.JudgmentAscension.Kind.DIVINE)))
                        .then(Commands.literal("transcendent").executes(c->enter(c.getSource(),JudgmentTrialProgress.Trial.TRANSCENDENCE)))
                        .then(Commands.literal("authority").executes(c->enter(c.getSource(),JudgmentTrialProgress.Trial.AUTHORITY)))
                        .then(Commands.literal("ascension").executes(c->enter(c.getSource(),JudgmentTrialProgress.Trial.ASCENSION))))
                .then(Commands.literal("practice").requires(JudgmentProgressCommands::mayEnter)
                        .then(Commands.literal("job").executes(c->practice(c.getSource(),JudgmentTrialProgress.Trial.JOB_CHANGE)))
                        .then(Commands.literal("transcendent").executes(c->practice(c.getSource(),JudgmentTrialProgress.Trial.TRANSCENDENCE))))
                .then(Commands.literal("leave").executes(c->leave(c.getSource(),false)))
                .then(Commands.literal("abandon").executes(c->leave(c.getSource(),true)))
                .then(Commands.literal("claim").requires(JudgmentProgressCommands::mayEnter).executes(c->claim(c.getSource()))));
    }
    private static boolean mayEnter(CommandSourceStack source){
        return com.huntersandgates.release.Alpha1Profile.permitsNewAdvancement("judgment")
                || com.huntersandgates.monarch.MonarchNativeAccess.identity(source.getEntity())
                        .filter("judgment"::equals).isPresent();
    }
    private static int enter(CommandSourceStack source)throws CommandSyntaxException{
        tell(source,JudgmentHall.enter(source.getPlayerOrException()));return 1;
    }
    private static int enter(CommandSourceStack source,JudgmentTrialProgress.Trial trial)throws CommandSyntaxException{
        if(com.huntersandgates.families.sans.ranged.RangedJobTrial.adopted(source.getPlayerOrException())){
            if(trial==JudgmentTrialProgress.Trial.AUTHORITY)return lastJudgment(source);
            if(trial==JudgmentTrialProgress.Trial.TRANSCENDENCE)return ascension(source,com.huntersandgates.policy.JudgmentAscension.Kind.BEYOND_SOVEREIGN);
            if(trial==JudgmentTrialProgress.Trial.ASCENSION)return ascension(source,com.huntersandgates.policy.JudgmentAscension.Kind.DIVINE);
        }
        tell(source,JudgmentHall.enter(source.getPlayerOrException(),trial));return 1;
    }
    private static int ascension(CommandSourceStack source,com.huntersandgates.policy.JudgmentAscension.Kind kind)throws CommandSyntaxException{
        tell(source,com.huntersandgates.families.sans.ranged.RangedAscensionTrials.enter(source.getPlayerOrException(),kind));return 1;
    }
    private static int lastJudgment(CommandSourceStack source)throws CommandSyntaxException{
        tell(source,com.huntersandgates.families.sans.ranged.RangedLastJudgmentTrial.enter(source.getPlayerOrException()));return 1;
    }
    private static int practice(CommandSourceStack source,JudgmentTrialProgress.Trial trial)throws CommandSyntaxException{
        tell(source,JudgmentHall.practice(source.getPlayerOrException(),trial));return 1;
    }
    private static int leave(CommandSourceStack source,boolean abandon)throws CommandSyntaxException{
        if(com.huntersandgates.families.sans.ranged.RangedAscensionTrials.ownsReturn(source.getPlayerOrException())){
            tell(source,com.huntersandgates.families.sans.ranged.RangedAscensionTrials.leave(source.getPlayerOrException(),abandon));return 1;
        }
        if(com.huntersandgates.families.sans.ranged.RangedLastJudgmentTrial.ownsReturn(source.getPlayerOrException())){
            tell(source,com.huntersandgates.families.sans.ranged.RangedLastJudgmentTrial.leave(source.getPlayerOrException(),abandon));return 1;
        }
        tell(source,JudgmentHall.leave(source.getPlayerOrException(),abandon));return 1;
    }
    private static int claim(CommandSourceStack source)throws CommandSyntaxException{
        var owner=source.getPlayerOrException();
        if(!JudgmentVesselClaim.ready(owner)){
            source.sendFailure(Component.literal("Soul Warden is locked. Complete the native Job Change and the Judgment Hall trial, then return to the Overworld."));return 0;
        }
        // Open the already-authorized native selection UI. No free job command,
        // no forced choice and no operator-only selection reset.
        net.solocraft.util.JobChangeQuestManager.requestSelectionScreen(owner);
        tell(source,"Select Soul Warden in the native Vessel screen. Native claim limits apply.");return 1;
    }
    /** Read only the same native and returned records as the actual entry paths.
     * Display order never changes the legacy certificate bits. */
    private static int trials(CommandSourceStack source)throws CommandSyntaxException{
        var owner=source.getPlayerOrException();
        if(!RangedJobTrial.adopted(owner))return status(source);
        var job=JudgmentNativeAccess.view(owner).orElse(null);
        if(job==null||!job.ownsSans()||owner.isCreative()){
            source.sendFailure(Component.literal("Use a Survival hunter with a native class."));return 0;
        }
        tell(source,"1. Trial of Judgment — complete the six chambers and select Soul Warden.");
        tell(source,"2. The Last Judgment — defeat the Last Judge and return for Partial Authority.");
        tell(source,"3. Beyond the Sovereign — earn Complete Authority first.");
        tell(source,"4. Divine Qualification — complete Beyond the Sovereign and return safely.");
        if(!PowerPolicyServer.authorityHealthy(owner.server)){
            source.sendFailure(Component.literal("Judgment history is unavailable. Your records are preserved."));return 0;
        }
        if(RangedAscensionTrials.ownsReturn(owner))tell(source,RangedAscensionTrials.status(owner));
        else if(RangedLastJudgmentTrial.ownsReturn(owner))tell(source,RangedLastJudgmentTrial.status(owner));
        else if(RangedJobTrial.pendingReturn(owner))tell(source,RangedJobTrial.status(owner));
        else if(!job.system())tell(source,"Awaken the System before beginning Job Change.");
        else if(!job.soulWarden()&&!job.vacant())tell(source,"A different Vessel already occupies your Job slot.");
        else if(!job.soulWarden()){
            if(JudgmentVesselClaim.ready(owner))tell(source,"Choose Soul Warden with /hunterjudgment claim.");
            else if(!job.selectionPending()||!job.nativePointsMet()||job.jobLevel()<=0||job.level()<job.jobLevel()||job.nativeFinished())
                tell(source,"Finish the native Job Change quest and earn its points. Current level "+job.level()+", required level "+job.jobLevel()+".");
            else{
                tell(source,RangedJobTrial.status(owner));
                tell(source,"On safe Overworld ground use /hunterjudgment enter job.");
            }
        }else if(!RangedJobTrial.completedNativeJob(owner)){
            tell(source,"Check your Soul Warden return and ownership with /hunterjudgment status.");
        }else switch(RangedEarnedDevelopment.current(owner)){
            case DIVINE -> tell(source,RangedAscensionTrials.status(owner));
            case TRANSCENDENT -> tell(source,"For Divine Qualification use /hunterjudgment enter divine.");
            case COMPLETE_AUTHORITY -> tell(source,"For Beyond the Sovereign use /hunterjudgment enter beyond_sovereign.");
            case PARTIAL_AUTHORITY -> tell(source,RangedCompletionAchievements.status(owner));
            default -> {
                if(PowerPolicyServer.lastJudgmentInheritance(owner.server,owner.getUUID()).isPresent())
                    tell(source,RangedLastJudgmentTrial.status(owner));
                else tell(source,"To face the Last Judge use /hunterjudgment enter last_judgment.");
            }
        }
        return 1;
    }
    private static int status(CommandSourceStack source)throws CommandSyntaxException{
        var owner=source.getPlayerOrException();
        var personal=com.huntersandgates.families.sans.ranged.JudgmentDevelopment.status(owner);
        if(!personal.isEmpty()){
            for(var line:personal)owner.sendSystemMessage(Component.literal(line));
            return 1;
        }
        if(com.huntersandgates.families.sans.ranged.RangedJobTrial.adopted(owner)){
            var nativeJob=JudgmentNativeAccess.view(owner).orElse(null);
            if(nativeJob==null||!nativeJob.ownsSans()){source.sendFailure(Component.literal("A survival hunter with a native class is required."));return 0;}
            tell(source,JudgmentHall.status(owner));
            tell(source,"Native Job Change: level "+nativeJob.level()+"/"+nativeJob.jobLevel()+", earned points met="+nativeJob.nativePointsMet()+", selection pending="+nativeJob.selectionPending()+".");
            tell(source,"Soul Warden: "+(nativeJob.soulWarden()?"native Vessel owned":JudgmentVesselClaim.ready(owner)?"eligible to select":"locked"));
            com.huntersandgates.families.sans.ranged.RangedEarnedDevelopment.title(owner)
                    .ifPresent(title->tell(source,"Judgment title: "+title));
            tell(source,com.huntersandgates.families.sans.ranged.RangedLastJudgmentTrial.status(owner));
            tell(source,com.huntersandgates.families.sans.ranged.RangedCompletionAchievements.status(owner));
            tell(source,com.huntersandgates.families.sans.ranged.RangedAscensionTrials.status(owner));
            tell(source,"Use /hunterjudgment trials for your next step, or /hunterjudgment leave to return from a trial.");return 1;
        }
        if(!PowerCombat.eligible(owner,PowerFamily.SANS)){
            source.sendFailure(Component.literal("An awakened Sans owner is required."));return 0;
        }
        var progress=PowerProgression.get(owner).map(p->p.families().get("sans"));
        var trial=JudgmentTrialStore.read(owner);
        var nativeJob=JudgmentNativeAccess.view(owner);
        if(progress.isEmpty()||trial.isEmpty()||nativeJob.isEmpty()){
            source.sendFailure(Component.literal("Judgment progression is unavailable; original saved data preserved."));return 0;
        }
        var value=progress.get();
        int mask=SansBranchMastery.mask(value);
        tell(source,"Judgment: "+Integer.bitCount(mask)+"/6 Master branch certifications. Ordinary mastery: "+value.earned().displayName());
        if(!SansBranchMastery.eligible(value))tell(source,"Branch certifications become available after ordinary Master mastery.");
        for(var branch:SansBranchMastery.Branch.values()){
            var required=SansBranchMastery.requirements(branch);
            if(required.isEmpty()){tell(source,branch.label()+": locked pending native weapon integration.");continue;}
            tell(source,branch.label()+": "+((mask&branch.bit())!=0?"certified":"not certified"));
            for(var goal:required){
                if(value.completed().contains(goal.id())){tell(source,"  "+goal.id()+": completed");continue;}
                var evidence=value.evidence().getOrDefault(goal.id(),ChallengeProgress.EMPTY);
                tell(source,"  "+goal.id()+": outcomes "+evidence.outcomes()+"/"+goal.outcomes()
                        +", targets "+evidence.targets().size()+"/"+goal.distinctTargets()
                        +", encounters "+evidence.encounters().size()+"/"+goal.distinctEncounters());
            }
        }
        var save=trial.get();var job=nativeJob.get();
        tell(source,"Native job threshold: level "+job.jobLevel()+" (current "+job.level()+"); selection pending="+job.selectionPending()+", native points met="+job.nativePointsMet());
        tell(source,"New Transcendent threshold: effective level "+SansQualification.effectiveLevel(owner,100)+"; qualification="+SansQualification.newTranscendent(owner)+"; independent of native job.");
        tell(source,"Native lineage stage: "+SansQualification.stage(owner)+".");
        for(String warning:SansQualification.configurationWarnings(owner))tell(source,warning);
        for(var kind:JudgmentTrialProgress.Trial.values())tell(source,kind+": "+(save.certified(kind)?"certified":save.activeTrial()==kind?"active, "+save.chambers()+"/"+JudgmentTrialRules.chamberCount(kind)+" rooms completed":SansQualification.lockReason(owner,kind).isEmpty()?"ready":SansQualification.lockReason(owner,kind)));
        tell(source,JudgmentHall.status(owner));
        tell(source,"Soul Warden: "+(job.soulWarden()?"native Vessel owned":JudgmentVesselClaim.ready(owner)?"eligible to select":"locked"));
        tell(source,"/hunterjudgment enter job|transcendent | practice job|transcendent | leave | abandon | claim. Authority and Ascension report the actual missing native prerequisite.");
        return 1;
    }
    private static void tell(CommandSourceStack source,String text){source.sendSuccess(()->Component.literal(text),false);}
}
