package com.huntersandgates.families.sans;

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
        event.getDispatcher().register(Commands.literal("hunterjudgment")
                .executes(c->status(c.getSource()))
                .then(Commands.literal("status").executes(c->status(c.getSource())))
                .then(Commands.literal("enter").executes(c->enter(c.getSource()))
                        .then(Commands.literal("job").executes(c->enter(c.getSource(),JudgmentTrialProgress.Trial.JOB_CHANGE)))
                        .then(Commands.literal("transcendent").executes(c->enter(c.getSource(),JudgmentTrialProgress.Trial.TRANSCENDENCE)))
                        .then(Commands.literal("authority").executes(c->enter(c.getSource(),JudgmentTrialProgress.Trial.AUTHORITY)))
                        .then(Commands.literal("ascension").executes(c->enter(c.getSource(),JudgmentTrialProgress.Trial.ASCENSION))))
                .then(Commands.literal("practice")
                        .then(Commands.literal("job").executes(c->practice(c.getSource(),JudgmentTrialProgress.Trial.JOB_CHANGE)))
                        .then(Commands.literal("transcendent").executes(c->practice(c.getSource(),JudgmentTrialProgress.Trial.TRANSCENDENCE))))
                .then(Commands.literal("leave").executes(c->leave(c.getSource(),false)))
                .then(Commands.literal("abandon").executes(c->leave(c.getSource(),true)))
                .then(Commands.literal("claim").executes(c->claim(c.getSource()))));
    }
    private static int enter(CommandSourceStack source)throws CommandSyntaxException{
        var p=source.getPlayerOrException();
        tell(source,com.huntersandgates.families.sans.ranged.RangedJobTrial.adopted(p)?com.huntersandgates.families.sans.ranged.RangedJobTrial.enter(p):JudgmentHall.enter(p));return 1;
    }
    private static int enter(CommandSourceStack source,JudgmentTrialProgress.Trial trial)throws CommandSyntaxException{
        var p=source.getPlayerOrException();
        if(com.huntersandgates.families.sans.ranged.RangedJobTrial.adopted(p)){
            tell(source,trial==JudgmentTrialProgress.Trial.JOB_CHANGE?com.huntersandgates.families.sans.ranged.RangedJobTrial.enter(p):"This redesigned trial remains locked pending its authored native qualification.");return 1;
        }
        tell(source,JudgmentHall.enter(p,trial));return 1;
    }
    private static int practice(CommandSourceStack source,JudgmentTrialProgress.Trial trial)throws CommandSyntaxException{
        var p=source.getPlayerOrException();
        tell(source,com.huntersandgates.families.sans.ranged.RangedJobTrial.adopted(p)?"Redesigned practice remains locked pending its native qualification.":JudgmentHall.practice(p,trial));return 1;
    }
    private static int leave(CommandSourceStack source,boolean abandon)throws CommandSyntaxException{
        var p=source.getPlayerOrException();
        tell(source,com.huntersandgates.families.sans.ranged.RangedJobTrial.adopted(p)?com.huntersandgates.families.sans.ranged.RangedJobTrial.leave(p,abandon):JudgmentHall.leave(p,abandon));return 1;
    }
    private static int claim(CommandSourceStack source)throws CommandSyntaxException{
        var owner=source.getPlayerOrException();
        if(!JudgmentVesselClaim.ready(owner)){
            if(com.huntersandgates.families.sans.ranged.RangedJobTrial.adopted(owner)){
                source.sendFailure(Component.literal("Soul Warden selection is unavailable. Check /hunterjudgment status and wait for any pending return or save."));return 0;
            }
            source.sendFailure(Component.literal("Soul Warden is locked. Complete the native Job Change and the Judgment Hall trial, then return to the Overworld."));return 0;
        }
        // Open the already-authorized native selection UI. No free job command,
        // no forced choice and no operator-only selection reset.
        net.solocraft.util.JobChangeQuestManager.requestSelectionScreen(owner);
        tell(source,"Select Soul Warden in the native Vessel screen. Native claim limits apply.");return 1;
    }
    private static int status(CommandSourceStack source)throws CommandSyntaxException{
        var owner=source.getPlayerOrException();
        if(!PowerCombat.eligible(owner,PowerFamily.SANS)){
            source.sendFailure(Component.literal("An awakened Sans owner is required."));return 0;
        }
        if(com.huntersandgates.families.sans.ranged.RangedJobTrial.adopted(owner)){
            tell(source,com.huntersandgates.families.sans.ranged.RangedJobTrial.status(owner));
            tell(source,"In Key Binds under Monarch controls, use Primary cast for Gaster, Secondary cast for bones and Control for gravity.");
            tell(source,"Hold Secondary cast or Control to open its wheel. Release to save your choice, then tap to cast.");
            if(com.huntersandgates.families.sans.ranged.RangedSovereignResistance.active(owner)){
                var scene=com.huntersandgates.families.sans.ranged.RangedCombatRuntime.manifestScene(owner);
                tell(source,scene.isPresent()?"Judgment Incarnate is active at tier "+scene.get().intensity()+" of 3. Tap Authority with Manifestation selected to end it."
                        :"Hold Authority and select Manifestation. Release, then tap Authority to activate Judgment Incarnate. It costs mana to start and maintain.");
            }
            tell(source,"Use /hunterjudgment leave or /hunterjudgment abandon to exit. Completed chambers are preserved.");
            return 1;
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
