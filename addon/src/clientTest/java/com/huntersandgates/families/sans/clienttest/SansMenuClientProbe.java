package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.families.sans.SansMenuNetwork;
import com.huntersandgates.families.sans.SansQualification;
import com.huntersandgates.families.sans.JudgmentAuthorityProgress;
import com.huntersandgates.families.sans.SansBlasterProfiles;
import com.huntersandgates.families.sans.SansRoadmapRules;
import com.huntersandgates.families.sans.SansSustainedProfiles;
import com.huntersandgates.families.sans.client.SansControlScreen;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEvolution;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.test.client.extensions.FamilyClientProbe.Host;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/** The production screen opens only from the real owner command and decoded
 * server packet. Page clicks use the actual widgets and all captures use the framebuffer. */
final class SansMenuClientProbe {
    private static final String ID="sans_gaster_constellation",PREFIX="probe_"+ID+"_menu_";
    // Preserve the complete pre-Monarch inventory independently of the live catalogue.
    // Exact packet equality below additionally requires every newly registered Sans root.
    private static final Set<String> LEGACY_ROOT_IDS=Set.of(
            "bone_barrage","gaster_blaster","sans_absolute_dominion","sans_absolute_judgment",
            "sans_authority","sans_autonomous_bone_manipulation","sans_battle_trance","sans_blaster_barrage",
            "sans_blaster_dome","sans_blaster_formation","sans_blaster_shield","sans_blaster_tunnel",
            "sans_blaster_wall","sans_blastermination","sans_blue_bones","sans_blue_soul",
            "sans_bone_armor","sans_bone_cage","sans_bone_fortress","sans_bone_lance",
            "sans_bone_platform","sans_bone_prison","sans_bone_spikes","sans_bone_storm",
            "sans_bone_vortex","sans_bone_wall","sans_bone_wave","sans_causality_lock",
            "sans_chain_shortcut","sans_concentrated_judgment","sans_counter_blaster","sans_crossfire",
            "sans_dimensional_shortcut","sans_emergency_shortcut","sans_final_judgment","sans_gaster_armageddon",
            "sans_gaster_colossus","sans_gaster_constellation","sans_gravity_reversal","sans_infinite_corridor",
            "sans_instinctive_dodge","sans_judgment_domain","sans_judgment_rain","sans_karmic_retribution",
            "sans_orange_bones","sans_orbital_blasters","sans_osteoforge","sans_phantom_step",
            "sans_quad_blasters","sans_shortcut_anchor","sans_skeletal_cataclysm","sans_skeletal_reconstruction",
            "sans_soul_crush","sans_soul_dominion","sans_soul_drain","sans_soul_grip",
            "sans_soul_immobilization","sans_soul_impact","sans_soul_levitation","sans_soul_marionette",
            "sans_soul_overdrive","sans_soul_restoration","sans_soul_slam","sans_spatial_exchange",
            "sans_spatial_prison","sans_spatial_pursuit","sans_tracking_blasters","sans_twin_blasters","shortcut");
    private static final Set<String> MONARCH_ROOT_IDS=Set.of("monarch_judgment_domain","monarch_judgment_manifestation");
    private static final Set<String> QUALIFIED_ROOT_IDS=Set.of("sans_absolute_dominion","sans_final_judgment",
            "sans_infinite_corridor","sans_gaster_armageddon");
    private record AuthorityReadout(Optional<AuthorityLedger.Progress> progress,String blocker,String nativeStage,
                                    boolean partial,boolean complete,boolean authority,boolean god) {
        String stage(){return progress.map(value->value.stage().name()).orElse("NONE");}
    }
    private SansMenuClientProbe() {}
    static void plan(Host host){
        CompoundTag[] progression={null};
        var expectedRoots=new AtomicReference<Map<String,String>>(Map.of());
        var expectedMenu=new AtomicReference<SansMenuNetwork.State>();
        var expectedAuthority=new AtomicReference<AuthorityReadout>();
        var expectedLocks=new AtomicReference<Map<String,String>>(Map.of());
        host.serverAction("retain actual qualification before opening Sans controls",p->{
            progression[0]=p.getData(PowerProfiles.PROGRESSION).copy();
            var roots=PowerCatalog.get().abilities().values().stream().filter(a->a.family().equals("sans"))
                    .collect(Collectors.toUnmodifiableMap(PowerCatalog.Ability::id,PowerCatalog.Ability::name));
            host.check(roots.keySet().containsAll(LEGACY_ROOT_IDS)&&roots.keySet().containsAll(MONARCH_ROOT_IDS),
                    "The original Sans roots and both Monarch techniques remain registered before native menu transport");
            expectedRoots.set(roots);
            var authority=authorityReadout(p);var menu=SansMenuNetwork.snapshot(p,false);
            host.check(authority.progress().isEmpty()&&!authority.partial()&&!authority.complete()&&!authority.authority()&&!authority.god(),
                    "This menu negative begins with the actual unattuned owner and no Partial, Complete, native Authority or God qualification");
            host.check(menu.progression().contains(JudgmentAuthorityProgress.describe(p))
                    &&(authority.blocker().isEmpty()||JudgmentAuthorityProgress.describe(p).equals(authority.blocker()))
                    &&!SansBlasterProfiles.available(p,SansBlasterProfiles.Profile.JUDGMENT)
                    &&!SansSustainedProfiles.available(p,SansSustainedProfiles.Mode.AUTHORITY),
                    "The production readout retains this owner's real attunement blocker or next step and rejects both unearned Authority profiles");
            expectedAuthority.set(authority);expectedMenu.set(menu);expectedLocks.set(lockedRoots(host,p,menu));
        });
        host.action("open production Sans controls with the owner command",()->Minecraft.getInstance().player.connection.sendCommand("huntersans menu"));
        host.await("actual owner menu packet opens its production screen",()->screen()!=null&&screen().page()==SansControlScreen.Page.LOADOUT
                &&screen().observedState().owner().equals(Minecraft.getInstance().player.getUUID()));
        host.action("assert the native server supplied the full loadout",()->{
            var received=screen().observedState().abilities().stream()
                    .collect(Collectors.toUnmodifiableMap(SansMenuNetwork.Ability::id,SansMenuNetwork.Ability::name));
            var expected=expectedRoots.get();
            boolean complete=received.equals(expected);
            host.check(complete,
                    "The production Loadout page received every registered Sans root with its exact native ID and name"
                            + (complete?"":"; expected="+new TreeMap<>(expected)+"; received="+new TreeMap<>(received)));
        });
        capture(host,SansControlScreen.Page.LOADOUT);
        page(host,SansControlScreen.Page.BLASTERS,"Blasters");
        host.action("assert the production Judgment button retains native qualification",()->host.check(screen().children().stream()
                .filter(Button.class::isInstance).map(Button.class::cast).anyMatch(button->button.getMessage().getString().contains("Judgment")&&!button.active),
                "The actual unavailable Judgment variant widget is disabled"));
        capture(host,SansControlScreen.Page.BLASTERS);
        page(host,SansControlScreen.Page.COLOSSUS,"Colossus");
        host.action("assert original-root refinements are visible as real controls",()->host.check(screen().children().stream()
                .filter(Button.class::isInstance).map(Button.class::cast).anyMatch(button->button.getMessage().getString().startsWith("Armor:")),
                "The production screen exposes the separately earned original-root profiles"));
        capture(host,SansControlScreen.Page.COLOSSUS);
        page(host,SansControlScreen.Page.PROGRESSION,"Progression");
        host.action("assert the exact native Authority progress and locks are visible",()->{
            var actual=screen().observedState();var expected=expectedMenu.get();
            host.check(actual.progression().equals(expected.progression())&&actual.certificates()==expected.certificates()
                    &&actual.availableVariants()==expected.availableVariants()&&actual.availableProfiles()==expected.availableProfiles()
                    &&(actual.availableVariants()&(1<<SansBlasterProfiles.Profile.JUDGMENT.ordinal()))==0
                    &&(actual.availableProfiles()&(1<<SansSustainedProfiles.Mode.AUTHORITY.ordinal()))==0
                    &&actual.abilities().stream().filter(a->QUALIFIED_ROOT_IDS.contains(a.id()))
                        .collect(Collectors.toUnmodifiableMap(SansMenuNetwork.Ability::id,SansMenuNetwork.Ability::lock)).equals(expectedLocks.get()),
                    "The decoded production page matches the actual native attunement/Partial/Complete progress, eligibility and locked unsupported roots");
        });
        host.captureScreen(PREFIX+"progression",ID,()->screen()!=null&&screen().page()==SansControlScreen.Page.PROGRESSION,
                ()->{var facts=new LinkedHashMap<>(details(screen().observedState(),SansControlScreen.Page.PROGRESSION));
                    var state=expectedAuthority.get();facts.put("authority_stage",state.stage());facts.put("attunement_blocked",!state.blocker().isEmpty());
                    facts.put("partial_qualified",state.partial());facts.put("complete_qualified",state.complete());
                    facts.put("true_authority",state.authority());facts.put("god_qualified",state.god());return facts;});
        host.action("close the production Sans control screen",()->click("Close"));
        host.await("production menu returns to native gameplay",()->Minecraft.getInstance().screen==null);
        host.serverAction("menu navigation preserves the actual qualification",p->host.check(
                progression[0].equals(p.getData(PowerProfiles.PROGRESSION))&&authorityReadout(p).equals(expectedAuthority.get())
                    &&lockedRoots(host,p,SansMenuNetwork.snapshot(p,false)).equals(expectedLocks.get()),
                "Opening and navigating the production menu changes no actual attunement, stage, native eligibility, skill or certificate"));
    }
    private static AuthorityReadout authorityReadout(ServerPlayer player){
        return new AuthorityReadout(PowerPolicyServer.authorityLedger(player.server).progress(PowerHolder.player(player.getUUID()),"judgment"),
                JudgmentAuthorityProgress.attunementBlocker(player),SansQualification.stage(player).name(),
                JudgmentAuthorityProgress.partialQualified(player),JudgmentAuthorityProgress.completeQualified(player),
                SansQualification.trueAuthority(player),SansQualification.godQualified(player));
    }
    private static Map<String,String> lockedRoots(Host host,ServerPlayer player,SansMenuNetwork.State state){
        var locks=new LinkedHashMap<String,String>();
        for(var id:QUALIFIED_ROOT_IDS){
            var ability=PowerCatalog.get().abilities().get(id);
            var observed=state.abilities().stream().filter(value->value.id().equals(id)).findFirst().orElseThrow();
            host.check(ability!=null&&(SansRoadmapRules.requiresTrueAuthority(id)||SansRoadmapRules.requiresGodQualification(id))
                    &&!PowerEvolution.canUse(player,ability)&&!observed.lock().isBlank(),
                    "The actual native admission and owner readout both keep this unearned root locked: "+id);
            locks.put(id,observed.lock());
        }
        return Map.copyOf(locks);
    }
    private static void page(Host host,SansControlScreen.Page page,String button){
        host.action("click the real Sans "+button+" page widget",()->click(button));
        host.await("production Sans "+button+" page opened",()->screen()!=null&&screen().page()==page);
    }
    private static void capture(Host host,SansControlScreen.Page page){
        host.captureScreen(PREFIX+page.name().toLowerCase(Locale.ROOT),ID,()->screen()!=null&&screen().page()==page,
                ()->details(screen().observedState(),page));
    }
    private static Map<String,Object> details(SansMenuNetwork.State state,SansControlScreen.Page page){
        var price=state.abilities().stream().filter(a->a.id().equals("gaster_blaster")).findFirst().orElseThrow();
        return Map.of("production_page",page.name(),"native_owner",state.owner().toString(),"native_mana",state.mana(),
                "native_maximum",state.maximum(),"registered_roots",state.abilities().size(),"displayed_gaster_quote",price.mana(),
                "selected_variant",state.variant(),"branch_certificates",Integer.bitCount(state.certificates()),
                "qualification_context","disposable gallery earned-state fixture; not a progression playthrough",
                "actual_server_packet",true);
    }
    private static SansControlScreen screen(){return Minecraft.getInstance().screen instanceof SansControlScreen value?value:null;}
    private static void click(String label){
        var screen=Objects.requireNonNull(screen());
        var button=screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(value->value.visible&&value.active&&value.getMessage().getString().equals(label)).findFirst().orElseThrow();
        double x=button.getX()+button.getWidth()/2.0,y=button.getY()+button.getHeight()/2.0;
        if(!screen.mouseClicked(x,y,0))throw new AssertionError("Actual Sans control widget rejected the click: "+label);
        screen.mouseReleased(x,y,0);
    }
}
