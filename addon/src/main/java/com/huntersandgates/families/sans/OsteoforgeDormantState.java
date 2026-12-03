package com.huntersandgates.families.sans;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/**
 * Returning forms reuse captured native values, never fabricated resource.
 * Time-dependent fields without a reviewed projection must be unchanged from
 * initialization. A mismatch refuses the transition instead of resetting it.
 */
final class OsteoforgeDormantState {
    private OsteoforgeDormantState(){}
    static Optional<OsteoforgeSwitchLedger.Snapshot> project(ServerPlayer owner,OsteoforgeSwitchLedger.Snapshot saved,
            OsteoforgeSwitchLedger.Snapshot baseline,OsteoforgeSwitchLedger.Snapshot live,long now){
        if(saved==null||baseline==null||live==null||saved.form()!=baseline.form()||saved.form()!=live.form()
                ||!saved.provider().equals(baseline.provider())||!saved.provider().equals(live.provider())
                ||now<saved.tick()||live.tick()!=now)return Optional.empty();
        try{
            var old=OsteoforgeStateCodec.decode(saved.payload(),saved.provider()).orElseThrow();
            var initial=OsteoforgeStateCodec.decode(baseline.payload(),saved.provider()).orElseThrow();
            var current=OsteoforgeStateCodec.decode(live.payload(),saved.provider()).orElseThrow();
            if(!old.idle()||!initial.idle()||!current.idle())return Optional.empty();
            long elapsed=now-saved.tick();
            var patch=EpicFightCapabilities.getServerPlayerPatch(owner);
            if(patch==null)return Optional.empty();
            var moon=saved.form()==OsteoforgeSwitchLedger.Form.ECLIPSE
                    ?OsteoforgeMoonlessDormancy.project(owner,saved,now):Optional.<OsteoforgeMoonlessDormancy.Projection>empty();
            if(saved.form()==OsteoforgeSwitchLedger.Form.ECLIPSE&&moon.isEmpty())return Optional.empty();
            var innate=slot(old.innate(),initial.innate(),current.innate(),patch.getSkill(SkillSlots.WEAPON_INNATE),
                    elapsed,saved.form(),moon.map(OsteoforgeMoonlessDormancy.Projection::innateKeys).orElse(List.of()));
            var passive=slot(old.passive(),initial.passive(),current.passive(),patch.getSkill(SkillSlots.WEAPON_PASSIVE),
                    elapsed,saved.form(),moon.map(OsteoforgeMoonlessDormancy.Projection::passiveKeys).orElse(List.of()));
            var state=new OsteoforgeStateCodec.State(saved.provider(),innate,passive);
            return OsteoforgeStateCodec.encode(state).map(bytes->new OsteoforgeSwitchLedger.Snapshot(saved.form(),saved.provider(),now,bytes));
        }catch(RuntimeException invalid){return Optional.empty();}
    }
    private static Optional<OsteoforgeStateCodec.Slot> slot(Optional<OsteoforgeStateCodec.Slot> saved,
            Optional<OsteoforgeStateCodec.Slot> baseline,Optional<OsteoforgeStateCodec.Slot> live,
            yesman.epicfight.skill.SkillContainer container,long elapsed,OsteoforgeSwitchLedger.Form form,
            List<OsteoforgeStateCodec.Key> projected){
        if(saved.isEmpty()){
            if(baseline.isPresent()||live.isPresent())throw new IllegalArgumentException("Slot shape changed");
            return Optional.empty();
        }
        var old=saved.orElseThrow();var initial=baseline.orElseThrow();var fresh=live.orElseThrow();
        if(!old.skill().equals(initial.skill())||!old.skill().equals(fresh.skill())||container==null||container.getSkill()==null
                ||!old.skill().equals(container.getSkill().getRegistryName().toString())
                ||Float.compare(old.maximum(),fresh.maximum())!=0||old.keys().size()!=initial.keys().size()
                ||old.keys().size()!=fresh.keys().size())throw new IllegalArgumentException("Native slot schema changed");
        var replacements=new HashMap<String,OsteoforgeStateCodec.Key>();for(var key:projected)replacements.put(key.id(),key);
        var result=new ArrayList<OsteoforgeStateCodec.Key>();
        for(int i=0;i<old.keys().size();i++){
            var key=old.keys().get(i);var start=initial.keys().get(i);var now=fresh.keys().get(i);
            if(!key.id().equals(start.id())||!key.id().equals(now.id()))throw new IllegalArgumentException("Native key schema changed");
            if(replacements.containsKey(key.id())){result.add(replacements.remove(key.id()));continue;}
            // Agony retains its own earned stack and attack counters.
            // A transient active flag is not portable between weapons.
            if(form==OsteoforgeSwitchLedger.Form.SPEAR&&old.skill().equals("wom:agony_plunge")
                    &&Set.of("wom:stack","wom:attacks").contains(key.id())){result.add(key);continue;}
            if(!Arrays.equals(key.bytes(),start.bytes()))throw new IllegalArgumentException("Unreviewed changed native key "+key.id());
            result.add(now);
        }
        if(!replacements.isEmpty())throw new IllegalArgumentException("Unknown projected key");
        float resource=old.resource();int stack=old.stack();
        // Native Staff uses global Epic Fight stamina; don't restore the display
        // gauge or grant stamina. Cooldown-type skills need a reviewed clock.
        String type=container.getSkill().getResourceType().name();
        if(type.equals("STAMINA")){resource=fresh.resource();stack=fresh.stack();}
        else if(type.equals("COOLDOWN")&&elapsed>0&&(Float.compare(old.resource(),initial.resource())!=0||old.stack()!=initial.stack()))
            throw new IllegalArgumentException("Unreviewed native cooldown gauge");
        return Optional.of(new OsteoforgeStateCodec.Slot(old.skill(),resource,old.maximum(),stack,0,
                OsteoforgeDormantRules.remaining(old.replacementCooldown(),elapsed),false,result));
    }
}
