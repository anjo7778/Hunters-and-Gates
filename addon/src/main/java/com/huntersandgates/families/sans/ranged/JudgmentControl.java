package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.PowerProgression;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Private preferences. Public knowledge is a separate, irreversible disclosure. */
public final class JudgmentControl {
    private JudgmentControl() {}
    public enum Mode { CONCEALED, RESTRAINED, AUTOMATIC, UNRESTRICTED }
    static Mode nextMode(Mode current) {
        return switch(current){
            case AUTOMATIC -> Mode.CONCEALED;
            case CONCEALED -> Mode.RESTRAINED;
            case RESTRAINED -> Mode.UNRESTRICTED;
            case UNRESTRICTED -> Mode.AUTOMATIC;
        };
    }
    public static Mode mode(ServerPlayer p) {
        if(!JudgmentAwakening.awakened(p))return Mode.AUTOMATIC;
        try { return Mode.valueOf(p.getData(PowerProfiles.JUDGMENT).getString("mode")); }
        catch(IllegalArgumentException absent){return Mode.AUTOMATIC;}
    }
    public static boolean concealed(ServerPlayer p){return mode(p)==Mode.CONCEALED;}
    public static boolean revealed(ServerPlayer p){
        return JudgmentAwakening.awakened(p) && p.getData(PowerProfiles.JUDGMENT).getBoolean("disclosed");
    }
    public static int select(ServerPlayer p,Mode mode){
        if(!JudgmentAwakening.awakened(p))return 0;
        var row=p.getData(PowerProfiles.JUDGMENT).copy();
        row.putString("mode",mode.name());p.setData(PowerProfiles.JUDGMENT,row);
        String hint=switch(mode){
            case CONCEALED -> "Mana signature concealed. Attacks remain visible. Output limited to 25%.";
            case RESTRAINED -> "Output limited to 50%.";
            case AUTOMATIC -> "Adapts to the encounter and keeps manual choices.";
            case UNRESTRICTED -> "Full earned output within mana and capacity limits.";
        };
        p.sendSystemMessage(Component.literal("Judgment · "+mode.name().toLowerCase(Locale.ROOT)+" · "+hint));
        return 1;
    }
    public static boolean currentDisclosure(ServerPlayer p){
        return revealed(p)&&identity(p).equals(p.getData(PowerProfiles.JUDGMENT).getString("disclosed_as"));
    }
    public static int reveal(ServerPlayer p){
        if(!JudgmentAwakening.awakened(p))return 0;
        String earnedIdentity=identity(p);
        if(earnedIdentity.equals(p.getData(PowerProfiles.JUDGMENT).getString("disclosed_as")))return 0;
        var row=p.getData(PowerProfiles.JUDGMENT).copy();
        row.putBoolean("disclosed",true);row.putString("disclosed_as",earnedIdentity);
        p.setData(PowerProfiles.JUDGMENT,row);
        if(net.neoforged.fml.ModList.get().isLoaded("hunter_society"))
            com.huntersandgates.monster.intelligence.hunter.NativeHunterIntelligence.observeJudgment(p,null);
        for(var witness:p.serverLevel().players())
            if(witness.distanceToSqr(p)<=32*32 && (witness==p||witness.hasLineOfSight(p)))
                witness.sendSystemMessage(Component.literal(p.getGameProfile().getName()+" has revealed "+earnedIdentity+"."));
        return 1;
    }
    private static String identity(ServerPlayer p){
        return switch(JudgmentDevelopment.title(p)){
            case UNCLAIMED,SOUL_WARDEN -> "Judgment";
            case GOD_OF_JUDGMENT -> "God of Judgment";
            default -> "Monarch of Judgment";
        };
    }
    static double limit(Mode mode){
        return switch(mode){case CONCEALED -> .25;case RESTRAINED -> .50;default -> 1;};
    }
    private static String next(ServerPlayer p){
        var family=PowerProgression.get(p).orElseThrow().families().get("sans");
        for(var goal:JudgmentDevelopment.NATURAL)if(goal.unlocks().ordinal()==family.earned().ordinal()+1){
            var progress=family.evidence().getOrDefault(goal.id(),com.huntersandgates.progression.ChallengeProgress.EMPTY);
            return "Next mastery · "+goal.unlocks()+" · "+progress.outcomes()+"/"+goal.outcomes()
                    +(goal.tactics().isEmpty()?" useful outcomes":" combinations")
                    +" · "+progress.targets().size()+"/"+goal.distinctTargets()+" opponents · "
                    +progress.encounters().size()+"/"+goal.distinctEncounters()+" encounters";
        }
        return switch(JudgmentDevelopment.current(p)){
            case MONARCH -> "Partial Authority needs 16 Karma targets, 2 difficult Gates and 3 exceptional victories.";
            case PARTIAL_AUTHORITY -> "Complete Authority needs 5 difficult Gates and 8 exceptional victories including 1 apex.";
            case COMPLETE_AUTHORITY -> "Transcendence needs 10 difficult Gates and 16 exceptional victories including 3 apex.";
            case TRANSCENDENT -> "Divine advancement needs 18 difficult Gates and 24 exceptional victories including 6 apex.";
            default -> JudgmentDevelopment.title(p)==com.huntersandgates.families.sans.JudgmentTrialRules.Stage.GOD_OF_JUDGMENT
                    ?"God of Judgment earned. Difficult Gates and apex victories develop capacity."
                    :"God of Judgment needs 30 difficult Gates and 40 exceptional victories including 12 apex.";
        };
    }
    public static String status(ServerPlayer p){
        var tier=JudgmentDevelopment.current(p);
        var h=JudgmentDevelopment.history(p);
        return identity(p)+" · "+tier.id+" · "+PowerProgression.earned(p,"sans")+" mastery · "
                +JudgmentDevelopment.capacity(p,tier,0)+" Gaster points · "+mode(p).name().toLowerCase(Locale.ROOT)
                +"\n"+next(p)+"\nKarma targets "+h.marks()+" · Difficult Gates "+h.gates()+" · Exceptional victories "+h.victories()
                +" ("+h.apex()+" apex). Use different abilities together against active enemies."
                +"\nSelect Presence on the Utility wheel and tap Utility to cycle output."
                +"\n/hunterjudgment mode <concealed|restrained|automatic|unrestricted> · /hunterjudgment reveal announces your identity to witnesses.";
    }
}
