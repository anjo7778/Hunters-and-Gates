package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.classes.HunterAdvancements;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerCatalog;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.network.SololevelingModVariables;

/** Bounded custody for five temporary native skills. This value never grants
 * a skill or authorizes a cast; only the private live arena exposes that right.
 * Cleanup does not restore native stats, resources, cooldowns or whole lists. */
final class RangedTrialSkills {
    static final List<String> ROOTS=List.of("gaster_blaster","bone_barrage","sans_soul_grip","shortcut","sans_emergency_shortcut");
    private RangedTrialSkills(){}
    static final class Loan {
        private final int learned;
        private final String selected;
        private Loan(int learned,String selected){
            if(learned<0||learned>=(1<<ROOTS.size())||selected==null||selected.getBytes(StandardCharsets.UTF_8).length>256
                    ||selected.codePoints().anyMatch(Character::isISOControl))throw new IllegalArgumentException("Invalid original trial skill custody");
            this.learned=learned;this.selected=selected;
        }
        CompoundTag encode(){var tag=new CompoundTag();tag.putInt("learned",learned);tag.putString("selected",selected);return tag;}
        static Loan decode(CompoundTag tag){
            if(!tag.getAllKeys().equals(Set.of("learned","selected"))||!tag.contains("learned",Tag.TAG_INT)||!tag.contains("selected",Tag.TAG_STRING))
                throw new IllegalArgumentException("Unknown trial skill custody preserved");
            return new Loan(tag.getInt("learned"),tag.getString("selected"));
        }
        /** Idempotently revoke only entries absent before this native loan.
         * A real subsequent Judgment claim owns its skills independently. */
        boolean restore(ServerPlayer p){
            if(p==null||!p.server.isSameThread()||!NativeHunterAccess.isAvailable(p))return false;
            if(HunterAdvancements.definition(p).filter(job->job.id().equals("judgment")).isPresent())return true;
            String current=NativeHunterAccess.selectedSkill(p);boolean selectionWasLoan=false;
            for(int i=0;i<ROOTS.size();i++)if((learned&(1<<i))==0){
                var ability=PowerCatalog.get().abilities().get(ROOTS.get(i));if(ability==null)return false;
                selectionWasLoan|=ability.name().equals(current);
                NativeHunterAccess.forget(p,ability.name());
            }
            // Preserve any new unrelated selection. Restore only the original
            // still-learned selection that removal of a loan just cleared.
            if(selectionWasLoan&&NativeHunterAccess.selectedSkill(p).isBlank()
                    &&!selected.isBlank()&&NativeHunterAccess.hasLearned(p,selected)){
                var vars=p.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null);
                if(vars==null||vars.isEmpty())return false;
                vars.get().PselectedPower=selected;vars.get().syncPlayerVariables(p);
            }
            for(int i=0;i<ROOTS.size();i++)if((learned&(1<<i))==0){
                var name=PowerCatalog.get().abilities().get(ROOTS.get(i)).name();
                if(NativeHunterAccess.hasLearned(p,name)||name.equals(NativeHunterAccess.selectedSkill(p)))return false;
                for(int slot=1;slot<=NativeHunterAccess.SKILL_SLOTS;slot++)if(name.equals(NativeHunterAccess.equipped(p,slot)))return false;
            }
            return true;
        }
    }
    static Optional<Loan> capture(ServerPlayer p){
        if(p==null||!p.server.isSameThread()||!NativeHunterAccess.isAvailable(p))return Optional.empty();
        int learned=0;String selected=NativeHunterAccess.selectedSkill(p);
        for(int i=0;i<ROOTS.size();i++){
            var ability=PowerCatalog.get().abilities().get(ROOTS.get(i));if(ability==null)return Optional.empty();
            if(NativeHunterAccess.hasLearned(p,ability.name()))learned|=1<<i;
            else{
                // An inconsistent pre-existing slot is original custody, not
                // permission to erase it or invent a learned skill for it.
                if(ability.name().equals(selected))return Optional.empty();
                for(int slot=1;slot<=NativeHunterAccess.SKILL_SLOTS;slot++)if(ability.name().equals(NativeHunterAccess.equipped(p,slot)))return Optional.empty();
            }
        }
        try{return Optional.of(new Loan(learned,selected));}catch(IllegalArgumentException invalid){return Optional.empty();}
    }
}
