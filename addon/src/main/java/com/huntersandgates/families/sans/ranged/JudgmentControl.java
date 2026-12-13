package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.power.PowerProfiles;
import java.util.Locale;
import com.huntersandgates.families.sans.JudgmentTrialRules.Stage;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** A private output preference on the original Association receipt. Neither a
 * public disclosure nor a revision of the saved manual attack selection. */
public final class JudgmentControl {
    private JudgmentControl() {}
    public enum Mode { CONCEALED, RESTRAINED, AUTOMATIC, UNRESTRICTED }
    static Mode nextMode(Mode current) {
        return switch(current) {
            case AUTOMATIC -> Mode.CONCEALED;
            case CONCEALED -> Mode.RESTRAINED;
            case RESTRAINED -> Mode.UNRESTRICTED;
            case UNRESTRICTED -> Mode.AUTOMATIC;
        };
    }
    static Optional<Mode> read(CompoundTag row) {
        if(!row.contains("mode"))return Optional.of(Mode.AUTOMATIC);
        try{return Optional.of(Mode.valueOf(row.getString("mode")));}
        catch(IllegalArgumentException invalid){return Optional.empty();}
    }
    public static Mode mode(ServerPlayer p) {
        if(!JudgmentAwakening.awakened(p))return Mode.AUTOMATIC;
        return read(p.getData(PowerProfiles.JUDGMENT)).orElse(Mode.CONCEALED);
    }
    public static boolean concealed(ServerPlayer p){return mode(p)==Mode.CONCEALED;}
    static RangedPresence.Mode presence(Mode mode) {
        return switch(mode) {
            case CONCEALED -> RangedPresence.Mode.CONCEALED;
            case UNRESTRICTED -> RangedPresence.Mode.UNRESTRICTED;
            case RESTRAINED, AUTOMATIC -> RangedPresence.Mode.NATURAL;
        };
    }
    static double ceiling(Mode mode,double intelligence) {
        return switch(mode) {
            case CONCEALED -> intelligence*.25;
            case RESTRAINED -> intelligence*.50;
            case AUTOMATIC, UNRESTRICTED -> intelligence;
        };
    }
    // Zero selects automatic output. Automatic head counts can assume at most
    // the player's permitted ceiling, even before the affordable quote exists.
    static double forecast(Mode mode,double intelligence,double fraction) {
        return fraction==0?ceiling(mode,intelligence):requested(mode,intelligence,fraction);
    }
    static double requested(Mode mode,double intelligence,double fraction) {
        return Math.min(ceiling(mode,intelligence),intelligence*fraction);
    }
    // An output change never grants permission to publish a title. Even a
    // promotion within the same public category needs a new explicit choice.
    static String identity(Stage stage) {
        return switch(stage) {
            case UNCLAIMED -> "";
            case SOUL_WARDEN -> "Judgment";
            case SOVEREIGN_OF_JUDGMENT, ABSOLUTE_JUDGMENT -> "Monarch of Judgment";
            case GOD_OF_JUDGMENT -> "God of Judgment";
        };
    }
    static boolean matches(Stage current,String stage,String label) {
        return current!=Stage.UNCLAIMED&&current.name().equals(stage)&&identity(current).equals(label);
    }
    public static boolean currentDisclosure(ServerPlayer p) {
        var qualification=JudgmentDevelopment.qualification(p).orElse(null);
        if(qualification==null||!qualification.current(p))return false;
        var row=p.getData(PowerProfiles.JUDGMENT);
        return row.getBoolean("disclosed")&&matches(qualification.title(),row.getString("disclosed_stage"),row.getString("disclosed_as"));
    }
    public static int reveal(ServerPlayer p) {
        var qualification=JudgmentDevelopment.qualification(p).orElse(null);
        if(qualification==null||!qualification.current(p)||qualification.title()==Stage.UNCLAIMED||currentDisclosure(p))return 0;
        var row=p.getData(PowerProfiles.JUDGMENT).copy();
        if(read(row).isEmpty())return 0;
        String label=identity(qualification.title());
        row.putBoolean("disclosed",true);
        row.putString("disclosed_as",label);
        row.putString("disclosed_stage",qualification.title().name());
        p.setData(PowerProfiles.JUDGMENT,row);
        if(net.neoforged.fml.ModList.get().isLoaded("hunter_society"))
            com.huntersandgates.monster.intelligence.hunter.NativeHunterIntelligence.observeJudgment(p,null);
        for(var witness:p.serverLevel().players())
            if(witness==p||witness.isAlive()&&!witness.isSpectator()&&!p.isInvisibleTo(witness)
                    &&witness.distanceToSqr(p)<=32*32&&witness.hasLineOfSight(p))
                witness.sendSystemMessage(Component.literal(p.getGameProfile().getName()+" has revealed "+label+"."));
        return 1;
    }
    public static int select(ServerPlayer p,Mode mode) {
        if(!JudgmentAwakening.awakened(p)||p.isCreative()||mode==null)return 0;
        var row=p.getData(PowerProfiles.JUDGMENT).copy();
        if(read(row).isEmpty()) {
            p.sendSystemMessage(Component.literal("Unreadable Judgment setting preserved. Your mana presence remains concealed."));
            return 0;
        }
        row.putString("mode",mode.name());
        p.setData(PowerProfiles.JUDGMENT,row);
        String hint=switch(mode) {
            case CONCEALED -> "Mana hidden. Attacks stay visible. Output capped at 25%.";
            case RESTRAINED -> "Output capped at 50%. Mana readable in combat.";
            case AUTOMATIC -> "Auto adapts to the encounter. Manual settings retained.";
            case UNRESTRICTED -> "Mana openly readable. Auto requests full output within earned limits.";
        };
        p.sendSystemMessage(Component.literal("Judgment · "+mode.name().toLowerCase(Locale.ROOT)+" · "+hint));
        return 1;
    }
}
