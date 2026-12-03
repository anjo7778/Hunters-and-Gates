package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.sans.*;
import com.huntersandgates.test.client.extensions.FamilyClientProbe.Host;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.api.HunterMana;
import yesman.epicfight.client.events.engine.ControlEngine;
import yesman.epicfight.client.input.EpicFightKeyMappings;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** Actual client command, native equipment snapshots and framebuffer evidence for every form. */
public final class OsteoforgeCycleClientProbe {
    private static final String ID=OsteoforgeSkillRules.ID,PREFIX="probe_"+ID+"_";
    private ItemStack displaced;
    private UUID owner,source;
    private boolean wasVanilla;
    private double paidBalance;
    private long switchedAt;
    private OsteoforgeSwitchLedger.StaffProvider provider;
    private String providerVersion="";
    private volatile Map<String,Object> nativeReadout=Map.of();
    private static final String CHARGED="wukong:biped/greatsage/xuli4";
    private volatile boolean observeCharge,holdHeavy;
    private volatile String serverHeavyAnimation="";
    private volatile double focusBefore,focusCharged,focusAfter;
    private static volatile Map<String,Object> waitDiagnostic=Map.of("planned",false);
    private final Map<String,WaitObservation> waitObservations=new LinkedHashMap<>();
    private static final class WaitObservation {
        long polls,lastSampleTick=Long.MIN_VALUE;
        boolean passed;
        Map<String,Object> firstRejected=Map.of(),latest=Map.of();
    }
    /** Immutable server-thread observations, safe to include even before this probe runs. */
    public static Map<String,Object> diagnostic(){
        var values=new LinkedHashMap<>(waitDiagnostic);
        values.put("latest_held_draw",OsteoforgeHeldRenderObservation.diagnostic());return Map.copyOf(values);
    }
    OsteoforgeCycleClientProbe(){
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre event)->{
            if(holdHeavy)EpicFightKeyMappings.WEAPON_INNATE_SKILL.setDown(true);
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event)->{
            if(!observeCharge||owner==null)return;
            var player=event.getServer().getPlayerList().getPlayer(owner);if(player==null)return;
            var patch=EpicFightCapabilities.getServerPlayerPatch(player);if(patch==null)return;
            var animation=patch.getAnimator().getPlayerFor(null).getRealAnimation();
            if(animation!=null&&CHARGED.equals(String.valueOf(animation.registryName())))serverHeavyAnimation=CHARGED;
            focusAfter=focus(patch.getSkill(SkillSlots.WEAPON_INNATE));
        });
    }
    void beforeCast(Host host){
        host.serverAction("prepare native Osteoforge held-item acceptance",p->{
            waitObservations.clear();waitDiagnostic=Map.of("planned",true,"waits",Map.of());
            var patch=EpicFightCapabilities.getServerPlayerPatch(p);wasVanilla=patch.isVanillaMode();
            displaced=p.getMainHandItem().copy();owner=p.getUUID();source=null;
            patch.toEpicFightMode(true);
            net.solocraft.util.CooldownManager.set(p,"mana_refresh",12000);
        });
        host.await("Osteoforge native combat mode synchronized",()->{
            var p=Minecraft.getInstance().player;var patch=p==null?null:EpicFightCapabilities.getPlayerPatch(p);
            return patch!=null&&!patch.isVanillaMode();
        });
    }
    void plan(Host host){
        host.awaitCapture("family_"+ID);
        observeServerAwait(host,"actual paid Agony handoff",OsteoforgeNativeForms.Form.SPEAR,1,p->{
            var value=OsteoforgeManifestation.current(p).orElse(null);
            if(value==null||!value.manifested()||value.form().orElse(null)!=OsteoforgeNativeForms.Form.SPEAR)return false;
            source=value.getUUID();provider=value.staffProvider();paidBalance=HunterMana.current(p);switchedAt=p.level().getGameTime();
            providerVersion=ModList.get().getModContainerById("wukong").map(mod->mod.getModInfo().getVersion().toString()).orElse("");
            host.check(provider==(providerVersion.equals(OsteoforgeNativeForms.WUKONG_STAFF_VERSION)
                    ?OsteoforgeSwitchLedger.StaffProvider.JINGUBANG:OsteoforgeSwitchLedger.StaffProvider.WOM),
                    "Paid source selects the exact admitted provider once");return true;
        });
        held(host,OsteoforgeNativeForms.Form.SPEAR,1);
        cycle(host,OsteoforgeNativeForms.Form.SPEAR,OsteoforgeNativeForms.Form.STAFF,1);
        held(host,OsteoforgeNativeForms.Form.STAFF,2);
        if(ModList.get().isLoaded("wukong"))chargedStaff(host);
        cycle(host,OsteoforgeNativeForms.Form.STAFF,OsteoforgeNativeForms.Form.ECLIPSE,2);
        held(host,OsteoforgeNativeForms.Form.ECLIPSE,3);
        cycle(host,OsteoforgeNativeForms.Form.ECLIPSE,OsteoforgeNativeForms.Form.SPEAR,3);
        held(host,OsteoforgeNativeForms.Form.SPEAR,4);
        observeServerAwait(host,"native dismissal window",OsteoforgeNativeForms.Form.SPEAR,4,p->OsteoforgeNativeSwitchWindow.ready(p));
        host.action("dismiss real manifested weapon from client",()->command("dismiss",4));
        observeServerAwait(host,"actual original hand item recovered",null,0,p->OsteoforgeManifestation.current(p).isEmpty()
                &&ItemStack.matches(displaced,p.getMainHandItem())&&!p.hasData(OsteoforgeEquipmentEscrow.STATE));
        host.await("restored ordinary item synchronized",()->{
            var p=Minecraft.getInstance().player;
            return p!=null&&ItemStack.matches(displaced,p.getMainHandItem())&&!OsteoforgeEquipmentEscrow.marked(p.getMainHandItem());
        });
        host.action("verify complete native weapon cycle",()->host.check(
                FamilyRenderAudit.snapshot().getOrDefault(ID,Set.of()).containsAll(Set.of("sans:osteoforge_summon",
                    "sans:osteoforge_held_spear","sans:osteoforge_held_staff","sans:osteoforge_held_eclipse",
                    "sans:osteoforge_eclipse_handle","sans:osteoforge_morph")),
                "All three held skeletal forms and the real morph renderer were observed"));
        host.serverAction("restore ordinary native combat mode and refresh timing",p->{
            host.check(HunterMana.current(p)==paidBalance,"Form switches and dismissal consumed no additional native mana");
            var patch=EpicFightCapabilities.getServerPlayerPatch(p);
            if(wasVanilla)patch.toVanillaMode(true);else patch.toEpicFightMode(true);
            net.solocraft.util.CooldownManager.set(p,"mana_refresh",0);
        });
        host.action("finish paid native staff observations",()->{observeCharge=false;holdHeavy=false;
            EpicFightKeyMappings.WEAPON_INNATE_SKILL.setDown(false);});
    }
    private void held(Host host,OsteoforgeNativeForms.Form form,long generation){
        String key=PREFIX+"held_"+form.name().toLowerCase(Locale.ROOT)+"_"+generation;
        observeServerAwait(host,"actual original weapon identity "+generation,form,generation,p->{
            var current=OsteoforgeManifestation.current(p).orElse(null);
            if(current==null||!current.manifested()||!current.getUUID().equals(source)
                    ||current.generation()!=generation||current.form().orElse(null)!=form)return false;
            host.check(current.staffProvider()==provider&&BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()).equals(current.nativeItemId(form)),
                    "Exact immutable native item provider verified for "+form.name()+" generation "+generation);
            if(!readNative(p,form))return false;
            host.check(HunterMana.current(p)==paidBalance,"No additional native mana at held generation "+generation);
            switchedAt=p.level().getGameTime();return true;
        });
        host.armCasterFrameCapture(key,ID,()->ready(form,generation)&&visibleNativeHandPose(form,generation)
                    &&(form!=OsteoforgeNativeForms.Form.STAFF||provider!=OsteoforgeSwitchLedger.StaffProvider.JINGUBANG||visibleStaffDraw())
                    &&FamilyRenderAudit.inFrame(ID,"osteoforge_held_"+form.name().toLowerCase(Locale.ROOT))
                    &&(form!=OsteoforgeNativeForms.Form.ECLIPSE||FamilyRenderAudit.inFrame(ID,"osteoforge_eclipse_handle")),
                ()->details(form,generation,"held",null));
        host.awaitCapture(key);
    }
    private void cycle(Host host,OsteoforgeNativeForms.Form from,OsteoforgeNativeForms.Form to,long generation){
        String key=PREFIX+"morph_"+generation;
        observeServerAwait(host,"native safe switch and request cooldown "+generation,from,generation,p->
                p.level().getGameTime()>=switchedAt+6&&OsteoforgeNativeSwitchWindow.ready(p)
                    &&(from!=OsteoforgeNativeForms.Form.STAFF||provider!=OsteoforgeSwitchLedger.StaffProvider.JINGUBANG||staffIdle(p))
                    &&readNative(p,from));
        host.armCasterFrameCapture(key,ID,()->ready(from,generation)&&FamilyRenderAudit.inFrame(ID,"osteoforge_morph"),
                ()->details(from,generation,"morph",to));
        host.action("send actual owner cycle command "+generation,()->command("cycle",generation));
        host.awaitCapture(key);
    }
    private Optional<OsteoforgeManifestation.Request> clientRequest(OsteoforgeNativeForms.Form form,long generation){
        var p=Minecraft.getInstance().player;if(p==null)return Optional.empty();
        if(!provider.name().equals(p.getMainHandItem().getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY)
                .copyTag().getCompound(OsteoforgeEquipmentEscrow.MARKER).getString("staff_provider")))return Optional.empty();
        return OsteoforgeManifestation.request(p.getMainHandItem()).filter(r->r.owner().equals(owner)
                &&r.source().equals(source)&&r.form()==form&&r.generation()==generation);
    }
    private Map<String,Object> details(OsteoforgeNativeForms.Form form,long generation,String phase,OsteoforgeNativeForms.Form to){
        var request=clientRequest(form,generation).orElseThrow();var p=Minecraft.getInstance().player;
        var fields=new LinkedHashMap<String,Object>();fields.put("owner",request.owner().toString());
        fields.put("source",request.source().toString());fields.put("generation",generation);
        fields.put("form",form.name());fields.put("phase",phase);
        fields.put("native_item",BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()).toString());
        fields.put("staff_provider",provider.name());fields.put("provider_version",providerVersion);
        fields.put("server_native",nativeReadout);fields.put("client_native",clientNative());
        fields.put("held_draw",OsteoforgeHeldRenderObservation.current(request).orElseThrow());
        if(to!=null)fields.put("to",to.name());
        return fields;
    }
    private void command(String action,long generation){
        var p=Minecraft.getInstance().player;
        var request=OsteoforgeManifestation.request(p.getMainHandItem()).filter(r->r.source().equals(source)
                &&r.owner().equals(owner)&&r.generation()==generation).orElseThrow();
        p.connection.sendCommand("hunterosteoforge "+action+" "+request.source()+" "+request.generation());
    }
    private boolean readNative(ServerPlayer player,OsteoforgeNativeForms.Form form){
        var patch=EpicFightCapabilities.getServerPlayerPatch(player);
        var capability=EpicFightCapabilities.getItemStackCapability(player.getMainHandItem());
        if(patch==null||capability==null)return false;
        var combos=capability.getAutoAttackMotion(patch).stream().map(a->a.registryName().toString()).toList();
        if(form==OsteoforgeNativeForms.Form.STAFF&&provider==OsteoforgeSwitchLedger.StaffProvider.JINGUBANG){
            var candidate=OsteoforgeWukongCandidate.inspectHeld(player);var inspection=OsteoforgeWukongSnapshot.capture(player);
            if(!candidate.matchesNativeProvider()||inspection.state().isEmpty())return false;
            var state=inspection.state().orElseThrow();
            nativeReadout=Map.of("item",BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem()).toString(),
                    "innate",state.innate().skill(),"passive",state.passive().skill(),"stance",state.stance().name(),
                    "style",state.style().skill(),"dodge",state.dodge().skill(),"combos",candidate.comboIds(),
                    "snapshot_tick",state.capturedTick(),"snapshot_valid",true);
        }else{
            var inspection=OsteoforgeNativeSnapshot.capture(player,form);if(inspection.isEmpty())return false;
            var state=inspection.orElseThrow();
            nativeReadout=Map.of("item",BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem()).toString(),
                    "innate",state.innate().toString(),"passive",state.passive().map(Object::toString).orElse(""),
                    "stance","WOM","style","","dodge","","combos",combos,
                    "snapshot_tick",state.snapshot().tick(),"snapshot_valid",true);
        }
        return true;
    }
    private Map<String,Object> clientNative(){
        var p=Minecraft.getInstance().player;if(p==null)return Map.of();
        var patch=EpicFightCapabilities.getLocalPlayerPatch(p);var cap=EpicFightCapabilities.getItemStackCapability(p.getMainHandItem());
        if(patch==null||cap==null)return Map.of();
        String innate=skill(patch.getSkill(SkillSlots.WEAPON_INNATE)),passive=skill(patch.getSkill(SkillSlots.WEAPON_PASSIVE));
        var values=new LinkedHashMap<String,Object>();values.put("item",BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()).toString());
        values.put("innate",innate);values.put("passive",passive);
        values.put("combos",cap.getAutoAttackMotion(patch).stream().map(a->a.registryName().toString()).toList());
        if(OsteoforgeWukongCandidate.ITEM.equals(BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()))){
            var stance=Arrays.stream(OsteoforgeWukongState.Stance.values()).filter(s->s.innate().equals(innate)).findFirst();
            if(stance.isEmpty())return Map.of();var s=stance.orElseThrow();
            values.put("stance",s.name());values.put("dodge",skill(patch.getSkill(SkillSlots.DODGE)));
            values.put("style",patch.getPlayerSkills().listSkillContainers().map(OsteoforgeCycleClientProbe::skill)
                    .filter(s.style()::equals).findFirst().orElse(""));
        }else{values.put("stance","WOM");values.put("style","");values.put("dodge","");}
        return Map.copyOf(values);
    }
    private boolean ready(OsteoforgeNativeForms.Form form,long generation){
        var request=clientRequest(form,generation);if(request.isEmpty()||OsteoforgeHeldRenderObservation.current(request.orElseThrow()).isEmpty())return false;
        return nativeSynchronized();
    }
    @SuppressWarnings("unchecked")
    private boolean visibleNativeHandPose(OsteoforgeNativeForms.Form form,long generation){
        var request=clientRequest(form,generation);if(request.isEmpty())return false;
        var draw=OsteoforgeHeldRenderObservation.current(request.orElseThrow()).orElse(Map.of());
        var transform=(Map<String,Object>)draw.getOrDefault("transform",Map.of());
        var mesh=(Map<String,Object>)draw.getOrDefault("mesh",Map.of());
        var before=(List<Number>)transform.getOrDefault("before",List.of());
        if(before.size()!=16||!(mesh.get("actor_scale") instanceof Number scale)
                ||!Double.isFinite(scale.doubleValue())||scale.doubleValue()<=0)return false;
        // The pinned native player scale is .9375. Its composite equip_item
        // animation grows Tool_R from .001 while the base still reports idle.
        // Wait for an actual meaningful hand pose; never normalize its matrix.
        // Morph captures deliberately keep their genuine shrinking poses.
        for(int column=0;column<3;column++){
            double x=before.get(column*4).doubleValue(),y=before.get(column*4+1).doubleValue(),z=before.get(column*4+2).doubleValue();
            double basis=Math.sqrt(x*x+y*y+z*z);
            if(!Double.isFinite(basis)||basis<.8*scale.doubleValue())return false;
        }
        return true;
    }
    private boolean nativeSynchronized(){var client=clientNative();return !client.isEmpty()
            &&client.entrySet().stream().allMatch(e->Objects.equals(e.getValue(),nativeReadout.get(e.getKey())));}
    private static String skill(SkillContainer slot){return slot==null||slot.getSkill()==null?"":slot.getSkill().getRegistryName().toString();}
    private static double focus(SkillContainer slot){return slot.getStack()+slot.getResource()/Math.max(1,slot.getMaxResource());}
    private static boolean nativeFlag(SkillContainer slot,String id){
        var manager=slot.getDataManager();return manager.keySet().stream()
                .filter(key->key.unwrapKey().orElseThrow().location().toString().equals(id))
                .anyMatch(key->Boolean.TRUE.equals(manager.getRawDataValue(key)));
    }
    private static boolean staffIdle(ServerPlayer player){
        var tag=player.getMainHandItem().getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        return tag.getInt("wukong_has_effect_timer")==0&&!tag.getBoolean("playing_wk_charged")
                &&OsteoforgeWukongSnapshot.capture(player).state().isPresent();
    }
    private void observeServerAwait(Host host,String name,OsteoforgeNativeForms.Form expected,long generation,
            Predicate<ServerPlayer> condition){
        host.serverAwait(name,player->{
            boolean ready=false;
            try{ready=condition.test(player);return ready;}
            finally{observeWait(player,name,expected,generation,ready);}
        });
    }
    private void observeWait(ServerPlayer player,String name,OsteoforgeNativeForms.Form expected,long generation,boolean ready){
        // The fifteen fixed waits retain only their first rejection and latest sample.
        // Inspection is read-only and at most once per server second, plus completion.
        var observation=waitObservations.get(name);
        if(observation==null){
            if(waitObservations.size()>=16)return;
            observation=new WaitObservation();waitObservations.put(name,observation);
        }
        observation.polls++;
        long now=player.serverLevel().getGameTime();
        if(!observation.latest.isEmpty()&&!ready&&now-observation.lastSampleTick<20)return;
        var values=new LinkedHashMap<String,Object>();
        values.put("tick",now);values.put("expected_form",expected==null?"NONE":expected.name());
        values.put("expected_generation",generation);values.put("condition_ready",ready);
        values.put("expected_source",source==null?"":source.toString());
        try{
            var current=OsteoforgeManifestation.current(player).orElse(null);
            if(current==null)values.put("manifestation",Map.of("present",false));
            else{
                var visual=current.visualFrame();
                values.put("manifestation",Map.of("present",true,"source",current.getUUID().toString(),
                        "expected_source_matches",current.getUUID().equals(source),"manifested",current.manifested(),
                        "generation",current.generation(),"form",current.form().map(Enum::name).orElse("NONE"),
                        "staff_provider",current.staffProvider().name(),"visual_phase",visual.getString("phase"),
                        "visual_start",visual.getLong("start"),"visual_duration",visual.getInt("duration")));
            }
            values.put("player",Map.of("alive",player.isAlive(),"on_ground",player.onGround(),
                    "swinging",player.swinging,"using_item",player.isUsingItem(),"passenger",player.isPassenger(),
                    "inventory_menu",player.containerMenu==player.inventoryMenu));
            var stack=player.getMainHandItem();var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
            var marker=tag.getCompound(OsteoforgeEquipmentEscrow.MARKER);
            values.put("held",Map.of("item",BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),
                    "count",stack.getCount(),"marker_generation",marker.getLong("generation"),
                    "marker_form",marker.getString("form"),"marker_provider",marker.getString("staff_provider"),
                    "original_item_matches",displaced!=null&&ItemStack.matches(displaced,stack),
                    "effect_timer",tag.getInt("wukong_has_effect_timer"),"playing_charged",tag.getBoolean("playing_wk_charged")));
            var patch=EpicFightCapabilities.getServerPlayerPatch(player);
            if(patch!=null){
                var state=patch.getEntityState();
                values.put("native_player",Map.of("vanilla_mode",patch.isVanillaMode(),"stunned",patch.isStunned(),
                        "holding",patch.isHoldingAny(),"state_present",state!=null,
                        "can_switch",state!=null&&state.canSwitchHoldingItem(),"attacking",state!=null&&state.attacking(),
                        "inaction",state!=null&&state.inaction(),"hurt",state!=null&&state.hurt(),
                        "knock_down",state!=null&&state.knockDown(),"can_use_skill",state!=null&&state.canUseSkill()));
                var slot=patch.getSkill(SkillSlots.WEAPON_INNATE);
                values.put("innate",Map.of("skill",skill(slot),"keys",observedKeys(slot)));
                if(OsteoforgeWukongCandidate.ITEM.equals(BuiltInRegistries.ITEM.getKey(stack.getItem())))
                    values.put("wukong_handoff",handoffDiagnostic(player,now));
            }
        }catch(RuntimeException|LinkageError invalid){values.put("observation_error",invalid.getClass().getSimpleName());}
        observation.latest=Map.copyOf(values);observation.lastSampleTick=now;observation.passed=ready;
        if(!ready&&observation.firstRejected.isEmpty())observation.firstRejected=observation.latest;
        var waits=new LinkedHashMap<String,Object>();
        waitObservations.forEach((stage,entry)->waits.put(stage,Map.of("polls_at_last_sample",entry.polls,
                "passed",entry.passed,"first_rejected",entry.firstRejected,"latest",entry.latest)));
        waitDiagnostic=Map.of("planned",true,"waits",Map.copyOf(waits));
    }
    private static Map<String,Object> observedKeys(SkillContainer slot){
        if(slot==null)return Map.of();
        var wanted=Set.of("protect_next_fall","thrust_protect_next_fall","key_pressing","is_charging",
                "is_in_special_attack","add_beans","damage_reduce","greatsage_pillar");
        var result=new LinkedHashMap<String,Object>();var manager=slot.getDataManager();
        for(var key:manager.keySet()){
            var id=key.unwrapKey().orElseThrow().location();
            if(!id.getNamespace().equals("wukong")||!wanted.contains(id.getPath()))continue;
            var value=manager.getRawDataValue(key);
            result.put(id.getPath(),value instanceof Boolean||value instanceof Integer||(value instanceof Float number&&Float.isFinite(number))
                    ?value:"unsupported primitive");
        }
        return Map.copyOf(result);
    }
    private static Map<String,Object> handoffDiagnostic(ServerPlayer player,long now){
        var values=new LinkedHashMap<String,Object>();var snapshot=OsteoforgeWukongSnapshot.capture(player);
        values.put("snapshot_present",snapshot.state().isPresent());values.put("snapshot_reason",snapshot.reason());
        snapshot.state().ifPresent(state->{values.put("stance",state.stance().name());values.put("snapshot_tick",state.capturedTick());
            values.put("snapshot_idle",state.idle());});
        try{
            // Test-only access to the same read-only helpers used by the paid controller.
            var rulesMethod=Class.forName("com.huntersandgates.families.sans.OsteoforgeWukongNativeRestore")
                    .getDeclaredMethod("rules",ServerPlayer.class);rulesMethod.setAccessible(true);
            var rulesValue=(Optional<?>)rulesMethod.invoke(null,player);
            var rules=rulesValue.filter(OsteoforgeWukongProjection.Rules.class::isInstance)
                    .map(OsteoforgeWukongProjection.Rules.class::cast);
            values.put("rules_present",rules.isPresent());
            var projected=snapshot.state().flatMap(state->rules.flatMap(r->OsteoforgeWukongProjection.project(state,now,r)));
            values.put("projection_present",projected.isPresent());
            values.put("projection_matches",snapshot.state().isPresent()&&projected.equals(snapshot.state()));
            var helper=Class.forName("com.huntersandgates.families.sans.OsteoforgeWukongHandoff");
            var idle=helper.getDeclaredMethod("itemIdle",ItemStack.class);idle.setAccessible(true);
            values.put("item_idle",Boolean.TRUE.equals(idle.invoke(null,player.getMainHandItem())));
            var capture=helper.getDeclaredMethod("capture",ServerPlayer.class,long.class,OsteoforgeWukongProjection.Rules.class);
            capture.setAccessible(true);
            values.put("capture_present",rules.isPresent()&&((Optional<?>)capture.invoke(null,player,now,rules.orElseThrow())).isPresent());
        }catch(ReflectiveOperationException|RuntimeException|LinkageError invalid){values.put("observation_error",invalid.getClass().getSimpleName());}
        return Map.copyOf(values);
    }
    private static KeyMapping greatSageKey(){
        try{return (KeyMapping)Class.forName("com.p1nero.wukong.client.keymapping.WukongKeyMappings").getField("GREATSAGE_STYLE").get(null);}
        catch(ReflectiveOperationException|LinkageError ex){throw new IllegalStateException("Missing original Great Sage key mapping",ex);}
    }
    private void chargedStaff(Host host){
        var form=OsteoforgeNativeForms.Form.STAFF;
        String charged=PREFIX+"staff_charged",neutral=PREFIX+"staff_after_charge";
        observeServerAwait(host,"paid original staff native charge preflight",form,2,p->{
            if(!staffIdle(p))return false;focusBefore=focus(EpicFightCapabilities.getServerPlayerPatch(p).getSkill(SkillSlots.WEAPON_INNATE));return true;
        });
        host.action("press actual original Great Sage stance mapping",()->greatSageKey().setDown(true));
        host.action("release actual original Great Sage stance mapping",()->greatSageKey().setDown(false));
        observeServerAwait(host,"paid native Great Sage stance and snapshot",form,2,p->readNative(p,form)&&"GREATSAGE".equals(nativeReadout.get("stance")));
        host.await("paid original Great Sage client synchronization",()->clientRequest(form,2).isPresent()
                &&nativeSynchronized()&&"GREATSAGE".equals(clientNative().get("stance")));
        host.action("hold actual native heavy key for paid staff",()->{observeCharge=true;holdHeavy=true;serverHeavyAnimation="";
            EpicFightKeyMappings.WEAPON_INNATE_SKILL.setDown(true);});
        observeServerAwait(host,"paid original heavy key reaches native server",form,2,p->nativeFlag(EpicFightCapabilities.getServerPlayerPatch(p).getSkill(SkillSlots.WEAPON_INNATE),"wukong:key_pressing"));
        host.action("request actual native paid staff heavy attack",()->{
            var patch=EpicFightCapabilities.getLocalPlayerPatch(Minecraft.getInstance().player);
            host.check(patch.getSkill(SkillSlots.WEAPON_INNATE).sendCastRequest(patch,ControlEngine.getInstance()).isExecutable(),
                    "Paid JinGuBang admits original native heavy request");
        });
        observeServerAwait(host,"actual native charging earns four paid staff Focus",form,2,p->{
            var slot=EpicFightCapabilities.getServerPlayerPatch(p).getSkill(SkillSlots.WEAPON_INNATE);
            if(slot.getStack()<4)return false;focusCharged=focus(slot);return true;
        });
        host.armCasterFrameCapture(charged,ID,()->ready(form,2)&&serverHeavyAnimation.equals(CHARGED)&&scaledDraw(),
                ()->chargeDetails("charged"));
        host.action("release actual native heavy key for paid staff",()->{holdHeavy=false;EpicFightKeyMappings.WEAPON_INNATE_SKILL.setDown(false);});
        host.awaitCapture(charged);
        observeServerAwait(host,"paid original heavy animation and item timers finish",form,2,p->staffIdle(p)&&readNative(p,form));
        host.serverAction("verify actual paid staff Focus spent without new hunter mana",p->{
            focusAfter=focus(EpicFightCapabilities.getServerPlayerPatch(p).getSkill(SkillSlots.WEAPON_INNATE));
            host.check(serverHeavyAnimation.equals(CHARGED)&&focusCharged>=4&&focusAfter<focusCharged,
                    "Paid original charged attack executes and consumes native Focus");
            host.check(HunterMana.current(p)==paidBalance,"Paid original charged attack does not repeat the hunter mana fee");
        });
        host.armCasterFrameCapture(neutral,ID,()->ready(form,2)&&neutralDraw(),()->chargeDetails("after_charge"));
        host.awaitCapture(neutral);
        host.action("release paid original charge observation",()->observeCharge=false);
    }
    @SuppressWarnings("unchecked")
    private boolean scaledDraw(){
        var request=clientRequest(OsteoforgeNativeForms.Form.STAFF,2);if(request.isEmpty())return false;
        var draw=OsteoforgeHeldRenderObservation.current(request.orElseThrow()).orElse(Map.of());
        var transform=(Map<String,Object>)draw.getOrDefault("transform",Map.of());
        var scale=(List<Number>)transform.getOrDefault("scale",List.of());
        return CHARGED.equals(draw.get("native_animation"))&&Boolean.TRUE.equals(transform.get("original_visual_matches"))
                &&scale.size()==3&&scale.get(1).doubleValue()>1.2&&visibleStaffDraw()&&FamilyRenderAudit.inFrame(ID,"osteoforge_held_staff");
    }
    @SuppressWarnings("unchecked")
    private boolean neutralDraw(){
        var request=clientRequest(OsteoforgeNativeForms.Form.STAFF,2);if(request.isEmpty())return false;
        var draw=OsteoforgeHeldRenderObservation.current(request.orElseThrow()).orElse(Map.of());
        var transform=(Map<String,Object>)draw.getOrDefault("transform",Map.of());
        return Boolean.FALSE.equals(transform.get("scale_enabled"))&&Boolean.FALSE.equals(transform.get("translation_enabled"))
                &&!CHARGED.equals(draw.get("native_animation"))
                &&visibleStaffDraw()
                &&FamilyRenderAudit.inFrame(ID,"osteoforge_held_staff");
    }
    @SuppressWarnings("unchecked")
    private boolean visibleStaffDraw(){
        var request=clientRequest(OsteoforgeNativeForms.Form.STAFF,2);if(request.isEmpty())return false;
        var draw=OsteoforgeHeldRenderObservation.current(request.orElseThrow()).orElse(Map.of());
        var mesh=(Map<String,Object>)draw.getOrDefault("mesh",Map.of());
        return mesh.get("longitudinal_span") instanceof Number span&&mesh.get("actor_scale") instanceof Number scale
                &&Double.isFinite(span.doubleValue())&&scale.doubleValue()>0&&span.doubleValue()>=2*scale.doubleValue();
    }
    private Map<String,Object> chargeDetails(String phase){
        var fields=new LinkedHashMap<>(details(OsteoforgeNativeForms.Form.STAFF,2,phase,null));
        fields.put("native_charge",Map.of("focus_before",focusBefore,"focus_charged",focusCharged,"focus_after",focusAfter,
                "server_animation",serverHeavyAnimation,"request","native stance KeyMapping and original heavy KeyMapping hold/release with native skill request"));
        return fields;
    }
}
