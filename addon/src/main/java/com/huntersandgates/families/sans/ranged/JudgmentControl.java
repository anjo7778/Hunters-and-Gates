package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.power.PowerProfiles;
import java.util.Locale;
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
    static double requested(Mode mode,double intelligence,double fraction) {
        return Math.min(ceiling(mode,intelligence),intelligence*fraction);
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
