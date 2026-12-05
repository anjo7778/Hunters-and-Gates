package com.huntersandgates.platform;

import com.huntersandgates.progression.AutomationControls;
import com.huntersandgates.society.SocietyPowerAccess;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.api.*;
import net.solocraft.entity.HunterEntity;

/** Native upkeep for an already-admitted autonomous construct. No synthetic NPC player mana. */
public final class PowerSustain {
    private PowerSustain(){}
    public static boolean autonomous(PowerCatalog.Ability ability){return ability!=null&&ability.family().equals("sans")&&ability.tier().equals("transcendence")
            &&ability.steps().stream().anyMatch(s->s.text("behavior","").equals("absolute_judgment"));}
    public static boolean supportsUpkeep(PowerCatalog.Ability ability){return com.huntersandgates.platform.extensions.FamilyModules.supportsUpkeep(ability)||autonomous(ability)||ability!=null&&ability.family().equals("fire")&&ability.tier().equals("transcendence")
            &&ability.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.FIELD&&s.text("mode","").equals("primordial"))
            ||ability!=null&&ability.family().equals("spirit_arsenal")&&ability.tier().equals("transcendence")
                &&ability.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.FORMATION&&s.text("behavior","").equals("armament")&&s.text("mode","").equals("dominion"));}
    public static boolean spend(LivingEntity actor,PowerEngine.StepLease lease,AutomationControls controls){
        if(lease==null||!lease.valid(actor)||!supportsUpkeep(PowerCatalog.get().abilities().get(lease.abilityId())))return false;
        if(actor instanceof ServerPlayer){
            int cost=com.huntersandgates.power.NativeManaPayments.quote(actor,AbilityCost.NOMINAL);double current=HunterMana.current(actor),maximum=HunterMana.maximum(actor);
            if(cost<0||!Double.isFinite(current)||!Double.isFinite(maximum)||maximum<=0)return false;
            return (HunterMana.isFree(actor)||cost>0&&current-cost>=maximum*controls.reservePercent()/100.0)
                    &&com.huntersandgates.power.NativeManaPayments.spend(actor,cost);
        }
        return actor instanceof HunterEntity hunter&&SocietyPowerAccess.sustain(hunter,lease.abilityId(),controls.reservePercent());
    }
}
