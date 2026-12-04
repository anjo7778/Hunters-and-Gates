package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.progression.PowerMasteryEvents;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.*;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.api.HunterMana;

/** Five deliveries of one original paid heal budget. No repeated purchase, refund, life steal or resource ledger. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class SansV2Restoration {
    private static final class Recovery {
        final PowerEngine.StepLease lease;final ServerLevel level;final float budget;float remaining;long next;int pulses;
        Recovery(ServerPlayer p,PowerEngine.StepLease lease,float budget){this.lease=lease;this.level=p.serverLevel();this.budget=this.remaining=budget;next=level.getGameTime()+20;}
    }
    private static final Map<ServerPlayer,Recovery> ACTIVE=new IdentityHashMap<>();
    private SansV2Restoration(){}
    public static boolean selected(ServerPlayer p){return p.hasData(SansV2Loadouts.DATA)&&p.getData(SansV2Loadouts.DATA).getInt("version")==2
            &&p.getData(SansV2Loadouts.DATA).getBoolean("sustained_restoration");}
    private static boolean qualified(ServerPlayer p){return SansV2Loadouts.usable(p,"sans_soul_restoration")&&SansPassiveRules.qualified(p,58,PowerMastery.EXPERT);}
    public static boolean request(ServerPlayer p,PowerEngine.StepLease lease){
        if(p==null||lease==null||!lease.abilityId().equals("sans_soul_restoration")||!lease.valid(p)||!qualified(p)
                ||HunterMana.isFree(p)||ACTIVE.containsKey(p)||ACTIVE.size()>=256)return false;
        float budget=SansTechniqueRules.restoration(p.getHealth(),p.getMaxHealth());if(budget<=0)return false;
        return NativeCastCommits.afterCommit(p,lease,receipt->{
            if(receipt.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&receipt.paidAmount()>0&&!receipt.borrowed()
                    &&receipt.abilityId().equals(lease.abilityId())&&lease.valid(p)&&qualified(p)&&!ACTIVE.containsKey(p)&&ACTIVE.size()<256)
                ACTIVE.put(p,new Recovery(p,lease,budget));
        });
    }
    public static boolean active(ServerPlayer p){return ACTIVE.containsKey(p);}
    public static void clear(net.minecraft.world.entity.LivingEntity p){ACTIVE.remove(p);}
    @SubscribeEvent public static void damage(LivingDamageEvent.Post e){if(e.getNewDamage()>0)clear(e.getEntity());}
    @SubscribeEvent public static void tick(ServerTickEvent.Post e){
        for(var entry:List.copyOf(ACTIVE.entrySet())){
            var p=entry.getKey();var r=entry.getValue();if(p.server!=e.getServer())continue;long now=r.level.getGameTime();
            if(!r.lease.valid(p)||p.level()!=r.level||!qualified(p)||now>r.next+1||p.getHealth()>=p.getMaxHealth()){clear(p);continue;}
            if(now<r.next)continue;
            float offered=r.pulses==4?r.remaining:Math.min(r.remaining,r.budget/5);
            r.remaining=Math.max(0,r.remaining-offered);
            float before=p.getHealth();p.heal(offered);r.pulses++;r.next+=20;
            PowerMasteryEvents.healed(p,p,r.lease,p.getHealth()-before);
            PowerEffectEntity.spawn(p,r.lease.abilityId(),PowerEffectEntity.AURA,p.position(),p.getEyePosition(),.8f,8);
            if(r.pulses>=5)clear(p);
        }
    }
    @SubscribeEvent public static void stop(ServerStoppedEvent e){ACTIVE.keySet().removeIf(p->p.server==e.getServer());}
    @SubscribeEvent public static void commands(RegisterCommandsEvent e){
        var root=Commands.literal("restoration");
        for(String profile:List.of("instant","sustained","advanced"))root.then(Commands.literal(profile).executes(c->{
            var p=c.getSource().getPlayerOrException();boolean sustained=profile.equals("sustained");
            if(!SansV2Loadouts.migrate(p)||sustained&&!qualified(p)||!SansV2Loadouts.select(p,SansV2Powers.SOUL_RESTORATION,
                    profile.equals("advanced")?"sans_skeletal_reconstruction":"sans_soul_restoration"))return 0;
            var next=p.getData(SansV2Loadouts.DATA).copy();next.putBoolean("sustained_restoration",sustained);p.setData(SansV2Loadouts.DATA,next);
            p.displayClientMessage(net.minecraft.network.chat.Component.literal("Soul Restoration profile: "+profile+". Native payment and shared recovery apply to your next cast."),true);return 1;
        }));
        e.getDispatcher().register(Commands.literal("huntersans").then(root));
    }
}
