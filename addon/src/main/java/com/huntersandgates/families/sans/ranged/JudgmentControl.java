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
        p.sendSystemMessage(Component.literal("Judgment output · "+mode.name().toLowerCase(Locale.ROOT)));
        return 1;
    }
    public static int reveal(ServerPlayer p){
        if(!JudgmentAwakening.awakened(p)||revealed(p))return 0;
        var row=p.getData(PowerProfiles.JUDGMENT).copy();
        row.putBoolean("disclosed",true);p.setData(PowerProfiles.JUDGMENT,row);
        for(var witness:p.serverLevel().players())
            if(witness.distanceToSqr(p)<=32*32 && (witness==p||witness.hasLineOfSight(p)))
                witness.sendSystemMessage(Component.literal(p.getGameProfile().getName()+" has revealed "+identity(p)+"."));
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
    public static String status(ServerPlayer p){
        var tier=JudgmentDevelopment.current(p);
        var h=JudgmentDevelopment.history(p);
        return identity(p)+" · "+tier.id+" · "+PowerProgression.earned(p,"sans")+" mastery · "
                +JudgmentDevelopment.capacity(p,tier,0)+" Gaster points · "+mode(p).name().toLowerCase(Locale.ROOT)
                +"\nKarma targets "+h.marks()+" · Difficult Gates "+h.gates()+" · Exceptional victories "+h.victories()
                +" ("+h.apex()+" apex). Use different abilities together against active enemies."
                +"\n/hunterjudgment mode <concealed|restrained|automatic|unrestricted> · /hunterjudgment reveal announces your identity to witnesses.";
    }
}
