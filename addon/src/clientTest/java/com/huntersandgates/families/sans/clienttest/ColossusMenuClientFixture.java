package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Disposable-world fixture only. Certificates are seeded explicitly; each source still pays natively. */
public final class ColossusMenuClientFixture {
    public static final ColossusRenewal.Settings INITIAL=new ColossusRenewal.Settings(false,true,25,
            ColossusRenewal.Priority.NORMAL,ColossusRenewal.Beam.DISABLED);
    private boolean hadRoster;
    private String originalRoster;
    private ColossusRenewal.Settings originalSettings;
    private NativeCastCommits.Subscription watch;
    private final List<NativeCastCommits.Receipt> receipts=new ArrayList<>();
    private final List<UUID> sources=new ArrayList<>();
    private double nativeMaximum;
    private volatile Map<String,Object> paymentEvidence=Map.of();
    public void beforeFirstCast(ServerPlayer player){
        require(ColossusMenuNetwork.snapshot(player).activeCount()==0,"Menu fixture must start without a live source");
        hadRoster=player.hasData(ColossusRecoveryStore.STATE);originalRoster=player.getData(ColossusRecoveryStore.STATE);
        originalSettings=settings(player);
        player.setData(ColossusRecoveryStore.STATE,new ColossusRoster(2,List.of(
                new ColossusRecovery(.85f),new ColossusRecovery(.55f),ColossusRecovery.INITIAL)).encode());
        configure(player,INITIAL);
        require(ColossusSessions.earnedLimit(player)==2,"Restored certificate fixture needs earned Transcendent mastery");
        nativeMaximum=HunterMana.maximum(player);
        watch=NativeCastCommits.observe(player,200,receipts::add).orElseThrow();
    }
    public boolean firstReady(ServerPlayer player){
        var roster=ColossusMenuNetwork.snapshot(player);
        if(roster.activeCount()!=1||!roster.slots().getFirst().orders())return false;
        require(receipts.size()==1,"First source must originate in the actual native gallery input");
        require(receipts.getFirst().paidAmount()==ColossusSkillRules.summonCost(nativeMaximum),"First source has wrong native price");
        if(watch!=null){watch.close();watch=null;}
        if(sources.isEmpty()){
            var anchors=anchors(player);require(anchors.size()==1,"First native input must own exactly one paid anchor");
            sources.add(anchors.getFirst().getUUID());
        }
        return true;
    }
    public void summonSecond(ServerPlayer player){
        var selected=ColossusMenuNetwork.snapshot(player);
        require(selected.selected()==1&&!selected.slots().get(1).active(),"Second source needs the selected dormant slot");
        double before=HunterMana.current(player);float yaw=player.getYRot();
        // Explicit fixture cooldown reset isolates another real full-price cast; no runtime payment is manufactured.
        AbilityCooldowns.clear(player,"huntersgates",ColossusSkillRules.ID);
        try(var second=NativeCastCommits.observe(player,100,receipts::add).orElseThrow()){
            player.setYRot(90);
            HunterAbilityRegistry.cast(player,PowerAbilities.byId(ColossusSkillRules.ID).name());
        }finally{player.setYRot(yaw);}
        int cost=ColossusSkillRules.summonCost(nativeMaximum);
        require(receipts.size()==2&&receipts.get(1).paidAmount()==cost&&HunterMana.current(player)==before-cost,
                "Second source must commit its own exact native debit");
        require(receipts.stream().allMatch(r->r.actorId().equals(player.getUUID())&&r.abilityId().equals(ColossusSkillRules.ID)
                &&r.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&!r.borrowed()),"Menu fixture receipts must belong to this owner's native Colossus inputs");
        var admitted=anchors(player).stream().filter(a->!sources.contains(a.getUUID())).toList();
        require(admitted.size()==1,"Second native input must admit exactly one new paid anchor");sources.add(admitted.getFirst().getUUID());
        require(!sources.getFirst().equals(sources.get(1)),"Paid sources must be distinct");
        var result=new LinkedHashMap<String,Object>();
        result.put("source_uuids",sources.stream().map(UUID::toString).toList());
        result.put("receipt_ids",receipts.stream().map(r->r.eventId().toString()).toList());
        result.put("paid_amounts",receipts.stream().map(NativeCastCommits.Receipt::paidAmount).toList());
        result.put("native_max_mana",nativeMaximum);paymentEvidence=Map.copyOf(result);
    }
    public Map<String,Object> paymentEvidence(){return paymentEvidence;}
    public void expect(ServerPlayer player,int selected,int active,String firstPhase,String secondPhase){
        var view=ColossusMenuNetwork.snapshot(player);
        require(view.capacity()==2&&view.selected()==selected&&view.activeCount()==active
                &&view.slots().get(0).phase().equals(firstPhase)&&view.slots().get(1).phase().equals(secondPhase),
                "Real server selected-source state disagrees with the menu action: "+view);
        var ids=anchors(player).stream().map(ColossusLeaseAnchor::getUUID).toList();
        require(ids.size()==active&&ids.contains(sources.getFirst()),"Unselected paid source changed");
        if(active==2)require(sources.size()==2&&ids.contains(sources.get(1)),"Selected paid source was replaced");
        else require(sources.size()<2||!ids.contains(sources.get(1)),"Dormant slot retained its paid source");
    }
    public void expectSettings(ServerPlayer player,ColossusRenewal.Settings settings){
        require(settings(player).equals(settings),"Actual saved recovery settings differ from the displayed request");
    }
    public void concurrentReserve(ServerPlayer player){
        command(player,"reserve 26");
    }
    public void concurrentSelection(ServerPlayer player){
        command(player,"select 2");
    }
    public void finish(ServerPlayer player){
        if(watch!=null){watch.close();watch=null;}
        require(receipts.size()==2,"Menu fixture lost its two original native payment receipts");
        PowerCombat.clear(player);
        require(ColossusMenuNetwork.snapshot(player).activeCount()==0,"Menu fixture leaked a paid source");
        configure(player,originalSettings);
        if(hadRoster)player.setData(ColossusRecoveryStore.STATE,originalRoster);else player.removeData(ColossusRecoveryStore.STATE);
        require(settings(player).equals(originalSettings)
                &&player.hasData(ColossusRecoveryStore.STATE)==hadRoster
                &&(!hadRoster||player.getData(ColossusRecoveryStore.STATE).equals(originalRoster)),"Menu fixture restoration failed");
    }
    private static List<ColossusLeaseAnchor> anchors(ServerPlayer player){
        return player.serverLevel().getEntitiesOfClass(ColossusLeaseAnchor.class,player.getBoundingBox().inflate(40),
                a->a.ownedBy(player)&&!a.isRemoved()&&a.fundedActive()&&a.leaseValid());
    }
    private static void configure(ServerPlayer player,ColossusRenewal.Settings options){
        command(player,"repair "+options.repair());command(player,"reconstruct "+options.rebuild());
        command(player,"reserve "+options.reserve());command(player,"priority "+options.priority().name().toLowerCase(java.util.Locale.ROOT));
        command(player,"beam "+options.beam().name().toLowerCase(java.util.Locale.ROOT));
        require(settings(player).equals(options),"Disposable settings fixture was not saved through actual commands");
    }
    private static void command(ServerPlayer player,String arguments){
        try{require(player.getServer().getCommands().getDispatcher().execute("huntercolossus "+arguments,player.createCommandSourceStack())==1,
                "Actual Colossus fixture command was refused: "+arguments);}
        catch(com.mojang.brigadier.exceptions.CommandSyntaxException invalid){throw new IllegalStateException(invalid);}
    }
    /** Observation only; avoid a split production/test-mod package or a new public runtime test API. */
    private static ColossusRenewal.Settings settings(ServerPlayer player){
        try{
            var method=ColossusRecoveryStore.class.getDeclaredMethod("settings",ServerPlayer.class);method.setAccessible(true);
            var value=(java.util.Optional<?>)method.invoke(null,player);
            return (ColossusRenewal.Settings)value.orElseThrow();
        }catch(ReflectiveOperationException failure){throw new IllegalStateException("Cannot observe actual saved Colossus settings",failure);}
    }
    private static void require(boolean value,String reason){if(!value)throw new IllegalStateException(reason);}
}
