package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.families.sans.SansMenuNetwork;
import com.huntersandgates.families.sans.SansQualification;
import com.huntersandgates.families.sans.JudgmentNativeAccess;
import com.huntersandgates.families.sans.JudgmentTrialProgress;
import com.huntersandgates.families.sans.client.SansControlScreen;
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
    private SansMenuClientProbe() {}
    static void plan(Host host){
        CompoundTag[] progression={null};
        JudgmentNativeAccess.View[] nativeState={null};
        String[] prerequisites=new String[2];
        host.serverAction("retain actual qualification before opening Sans controls",p->{
            progression[0]=p.getData(PowerProfiles.PROGRESSION).copy();
            nativeState[0]=JudgmentNativeAccess.view(p).orElseThrow();
            prerequisites[0]=SansQualification.lockReason(p,JudgmentTrialProgress.Trial.AUTHORITY);
            prerequisites[1]=SansQualification.lockReason(p,JudgmentTrialProgress.Trial.ASCENSION);
            host.check(!prerequisites[0].isBlank()&&!prerequisites[1].isBlank()
                    &&!SansQualification.trueAuthority(p)&&!SansQualification.godQualified(p),
                    "The disposable Transcendent gallery has genuine unearned Authority and Ascension prerequisites");
        });
        host.action("open production Sans controls with the owner command",()->Minecraft.getInstance().player.connection.sendCommand("huntersans menu"));
        host.await("actual owner menu packet opens its production screen",()->screen()!=null&&screen().page()==SansControlScreen.Page.LOADOUT
                &&screen().observedState().owner().equals(Minecraft.getInstance().player.getUUID()));
        host.action("assert the native server supplied only retained V2 techniques",()->{
            var abilities=screen().observedState().abilities();
            host.check(abilities.size()==67&&abilities.stream().noneMatch(a->com.huntersandgates.families.sans.SansV2Powers.retired(a.id())),
                    "The production Loadout retains all 67 V2 techniques and excludes the three retired identities");
            host.check(abilities.stream().map(a->com.huntersandgates.families.sans.SansV2Powers.parent(a.id()).orElseThrow()).distinct().count()==10,
                    "Every retained technique belongs to exactly the ten player-facing powers");
        });
        capture(host,SansControlScreen.Page.LOADOUT);
        page(host,SansControlScreen.Page.BLASTERS,"Blasters");
        host.action("assert the production Judgment button retains native qualification",()->host.check(screen().children().stream()
                .filter(Button.class::isInstance).map(Button.class::cast).anyMatch(button->button.getMessage().getString().contains("Judgment")&&!button.active),
                "The actual unavailable Judgment variant widget is disabled"));
        capture(host,SansControlScreen.Page.BLASTERS);
        host.action("open independent V2 formation and firing controls",()->click("Formation / firing"));
        host.await("server-derived V2 configuration widgets are visible",()->screen()!=null&&screen().children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .anyMatch(b->b.getMessage().getString().startsWith("Formation: ")));
        host.captureScreen(PREFIX+"blaster_matrix",ID,()->screen()!=null&&screen().page()==SansControlScreen.Page.BLASTERS,()->{
            var c=screen().observedState().controls();return Map.of("actual_server_packet",true,"formation",c.formation(),"firing",c.firing(),"targeting",c.targeting(),"quantity",c.blasterQuantity(),"earned_formations",c.formations());
        });
        host.action("choose one skull through the real V2 quantity widget",()->click("Quantity +"));
        host.await("actual native command refresh confirms the one-skull setting",()->screen()!=null&&screen().observedState().controls().blasterQuantity()==1);
        host.action("restore authored quantity through the real V2 widget",()->click("Quantity −"));
        host.await("actual native command confirms authored quantity",()->screen()!=null&&screen().observedState().controls().blasterQuantity()==0);
        page(host,SansControlScreen.Page.LOADOUT,"Loadout");
        host.action("choose the real Bone Manipulation power",()->click(com.huntersandgates.families.sans.SansV2Powers.BONE_MANIPULATION.title()));
        host.action("open the actual Bone profile controls",()->click("Options"));
        host.captureScreen(PREFIX+"bone_profiles",ID,()->screen()!=null&&screen().page()==SansControlScreen.Page.LOADOUT,()->{
            var c=screen().observedState().controls();return Map.of("actual_server_packet",true,"quantity",c.boneQuantity(),"size",c.boneSize(),"trajectory",c.boneTrajectory(),"targeting",c.boneTargeting(),"valid",c.valid());
        });
        page(host,SansControlScreen.Page.REFINEMENTS,"Refinements");
        host.action("assert original-root refinements are visible as real controls",()->host.check(screen().children().stream()
                .filter(Button.class::isInstance).map(Button.class::cast).anyMatch(button->button.getMessage().getString().startsWith("Armor:")),
                "The production screen exposes the separately earned original-root profiles"));
        capture(host,SansControlScreen.Page.REFINEMENTS);
        page(host,SansControlScreen.Page.PROGRESSION,"Progression");
        host.action("assert the actual earned Authority and Ascension prerequisites are visible",()->{
            var state=screen().observedState();
            host.check(state.progression().contains("Unavailable: True Authority.")&&state.progression().contains(prerequisites[0])
                    &&state.progression().contains("Unavailable: God of Judgment.")&&state.progression().contains(prerequisites[1])
                    &&!state.progression().contains("True Authority earned.")&&!state.progression().contains("God of Judgment earned."),
                    "The decoded native progress readout explains this owner's actual earned prerequisites without granting them");
            for(String id:List.of("sans_absolute_dominion","sans_final_judgment","sans_infinite_corridor","sans_gaster_armageddon")){
                String reason=id.equals("sans_gaster_armageddon")?prerequisites[1]:prerequisites[0];
                host.check(state.abilities().stream().anyMatch(a->a.id().equals(id)&&!a.lock().isBlank()&&a.lock().contains(reason)),
                        "The production loadout retains the actual earned prerequisite on "+id);
            }
        });
        capture(host,SansControlScreen.Page.PROGRESSION);
        host.action("close the production Sans control screen",()->click("Close"));
        host.await("production menu returns to native gameplay",()->Minecraft.getInstance().screen==null);
        host.serverAction("menu navigation preserves the actual qualification",p->host.check(
                progression[0].equals(p.getData(PowerProfiles.PROGRESSION))&&nativeState[0].equals(JudgmentNativeAccess.view(p).orElseThrow())
                        &&!SansQualification.trueAuthority(p)&&!SansQualification.godQualified(p),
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
