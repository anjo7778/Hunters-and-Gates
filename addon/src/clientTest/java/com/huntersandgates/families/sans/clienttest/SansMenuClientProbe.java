package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.families.sans.SansMenuNetwork;
import com.huntersandgates.families.sans.SansQualification;
import com.huntersandgates.families.sans.client.SansControlScreen;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.test.client.extensions.FamilyClientProbe.Host;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.nbt.CompoundTag;

/** The production screen opens only from the real owner command and decoded
 * server packet. Page clicks use the actual widgets and all captures use the framebuffer. */
final class SansMenuClientProbe {
    private static final String ID="sans_gaster_constellation",PREFIX="probe_"+ID+"_menu_";
    // The 69 original Sans roots, two Judgment roots and two adopted ranged utilities.
    // Keep this explicit: comparing the packet to its own runtime catalogue would hide omissions.
    private static final Set<String> EXPECTED_ROOT_IDS = Set.of(
            "bone_barrage", "shortcut",
            "gaster_blaster", "sans_authority",
            "sans_blaster_wall", "sans_twin_blasters",
            "sans_quad_blasters", "sans_crossfire",
            "sans_blaster_barrage", "sans_tracking_blasters",
            "sans_blaster_shield", "sans_counter_blaster",
            "sans_orbital_blasters", "sans_blaster_formation",
            "sans_concentrated_judgment", "sans_blaster_dome",
            "sans_blaster_tunnel", "sans_judgment_rain",
            "sans_bone_spikes", "sans_bone_wall",
            "sans_bone_prison", "sans_bone_wave",
            "sans_bone_armor", "sans_blue_bones",
            "sans_bone_storm", "sans_autonomous_bone_manipulation",
            "sans_blue_soul", "sans_soul_slam",
            "sans_gravity_reversal", "sans_soul_immobilization",
            "sans_chain_shortcut", "sans_emergency_shortcut",
            "sans_instinctive_dodge", "sans_karmic_retribution",
            "sans_judgment_domain", "sans_absolute_judgment",
            "sans_gaster_colossus", "sans_bone_lance",
            "sans_soul_impact", "sans_soul_restoration",
            "sans_soul_grip", "sans_bone_vortex",
            "sans_soul_crush", "sans_skeletal_cataclysm",
            "sans_skeletal_reconstruction", "sans_soul_dominion",
            "sans_blastermination", "sans_osteoforge",
            "sans_bone_platform", "sans_shortcut_anchor",
            "sans_bone_cage", "sans_spatial_pursuit",
            "sans_spatial_exchange", "sans_bone_fortress",
            "sans_soul_drain", "sans_soul_levitation",
            "sans_soul_marionette", "sans_soul_overdrive",
            "sans_battle_trance", "sans_causality_lock",
            "sans_orange_bones", "sans_phantom_step",
            "sans_spatial_prison", "sans_absolute_dominion",
            "sans_gaster_constellation", "sans_final_judgment",
            "sans_gaster_armageddon", "sans_dimensional_shortcut",
            "sans_infinite_corridor", "monarch_judgment_domain",
            "monarch_judgment_manifestation", "sans_awakened_eye",
            "sans_sovereign_break_free");
    private SansMenuClientProbe() {}
    static void plan(Host host){
        CompoundTag[] progression={null};
        host.serverAction("retain actual qualification before opening Sans controls",p->{
            host.check(PowerCombat.eligible(p,PowerFamily.SANS)&&p.connection!=null&&p.connection.hasChannel(SansMenuNetwork.State.TYPE.id()),
                    "The original gallery's native Sans owner and compatible client precede menu capture");
            progression[0]=p.getData(PowerProfiles.PROGRESSION).copy();
        });
        host.action("open production Sans controls with the owner command",()->Minecraft.getInstance().player.connection.sendCommand("huntersans menu"));
        host.await("actual owner menu packet opens its production screen",()->screen()!=null&&screen().page()==SansControlScreen.Page.LOADOUT
                &&screen().observedState().owner().equals(Minecraft.getInstance().player.getUUID()));
        host.action("assert the native server supplied the full loadout",()->{
            var ids=screen().observedState().abilities().stream().map(SansMenuNetwork.Ability::id).toList();
            var actual=new HashSet<>(ids);
            var missing=new TreeSet<>(EXPECTED_ROOT_IDS);missing.removeAll(actual);
            var unexpected=new TreeSet<>(actual);unexpected.removeAll(EXPECTED_ROOT_IDS);
            host.check(ids.size()==EXPECTED_ROOT_IDS.size()&&actual.equals(EXPECTED_ROOT_IDS),
                    "The production Loadout page received all 73 registered Sans roots exactly once, with no unrelated row"
                            +"; expected="+EXPECTED_ROOT_IDS.size()+", received="+ids.size()+", missing="+missing
                            +", unexpected="+unexpected+", duplicates="+(ids.size()-actual.size()));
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
        host.action("assert the genuine Authority limitation is visible",()->host.check(screen().observedState().progression().contains("Authority")
                &&screen().observedState().progression().contains("unavailable"),"The native progress readout explains unavailable Authority without granting it"));
        capture(host,SansControlScreen.Page.PROGRESSION);
        host.action("close the production Sans control screen",()->click("Close"));
        host.await("production menu returns to native gameplay",()->Minecraft.getInstance().screen==null);
        host.serverAction("menu navigation preserves the actual qualification",p->host.check(
                progression[0].equals(p.getData(PowerProfiles.PROGRESSION))&&!SansQualification.trueAuthority(p)&&!SansQualification.godQualified(p),
                "Opening and navigating the production menu grants no skill, certificate, Authority, or God qualification"));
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
