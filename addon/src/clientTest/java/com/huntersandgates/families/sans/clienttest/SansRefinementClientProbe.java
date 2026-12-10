package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.entity.PowerFormationEntity;
import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.SansSustainedProfiles.Mode;
import com.huntersandgates.families.sans.clienttest.mixin.JudgmentStoreClientTestAccess;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.power.*;
import com.huntersandgates.test.client.extensions.FamilyClientProbe;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.network.SololevelingModVariables;

/** Original finite gallery proof is retained. A second actual native admission
 * captures each separately earned profile, then restores the disposable fixture. */
final class SansRefinementClientProbe implements FamilyClientProbe {
    private final Map<String,Fixture> fixtures=new HashMap<>();
    public String familyId(){return "sans";}
    public boolean supports(PowerCatalog.Ability ability){return SansSustainedProfiles.forRoot(ability.id())!=Mode.NONE;}
    public boolean runAfterOriginalGameplay(PowerCatalog.Ability ability){
        // The finite Shield fires only after the gallery's real hostile arrow.
        // Observe that original source before replacing it with paid Guardian.
        return SansSustainedProfiles.forRoot(ability.id())==Mode.GUARDIAN;
    }
    public void beforeCast(Host host,PowerCatalog.Ability ability){
        var f=new Fixture(ability);fixtures.put(ability.id(),f);
        host.serverAction("preserve the original finite gallery profile "+ability.id(),p->{
            f.priorPreferences=p.getPersistentData().getCompound("PlayerPersisted").copy();
            host.check(SansSustainedProfiles.select(p,f.mode,false),"The original root remains the first native gallery cast");
        });
    }
    public void plan(Host host,PowerCatalog.Ability ability){
        var f=fixtures.get(ability.id());String prefix="probe_"+ability.id()+"_refinement_";
        host.awaitCapture("family_"+ability.id());
        if(ability.steps().stream().anyMatch(step->step.type()==PowerCatalog.Operator.BEAM))host.awaitCapture("firing_"+ability.id());
        host.serverAction("prepare independent refinement qualification fixture "+f.mode.id(),p->f.prepare(host,p));
        if(f.mode==Mode.AUTHORITY){
            denied(host,f,prefix);return;
        }
        host.action("select refinement through the actual owner command "+f.mode.id(),()->command(f.mode,"on"));
        host.serverAwait("selected refinement is independently eligible "+f.mode.id(),p->SansSustainedProfiles.snapshot(p,ability).active()
                &&SansSustainedProfiles.snapshot(p,ability).eligible(p)&&SansCombatStates.safeExit(p));
        host.action("clear the finite source draw observation "+f.mode.id(),()->FamilyRenderAudit.reset(ability.id()));
        host.armCasterFrameCapture(prefix+"idle",ability.id(),()->f.drawn(false),()->f.details("paid_idle"));
        host.serverAction("cast the original native root with its selected refinement "+f.mode.id(),p->f.cast(host,p));
        host.awaitCapture(prefix+"idle");
        host.serverAction("assert the independently paid source behind the rendered profile "+f.mode.id(),p->host.check(
                f.source!=null&&!f.source.isRemoved()&&f.source.fundedActive()&&f.source.refinementMode()==f.mode
                        &&f.source.nodeCount()==f.mode.nodes,"The actual native admission owns the rendered "+f.mode.id()+" source"));
        if(f.mode==Mode.ORBIT||f.mode==Mode.LEGION){
            host.serverAwait("original startup charge completed before a refinement volley "+f.mode.id(),p->f.source.fundedActive()
                    &&p.level().getGameTime()>=f.started+f.source.chargeTicks()+2);
            host.armCasterFrameCapture(prefix+"firing",ability.id(),()->f.drawn(true),()->f.details("paid_four_node_volley"));
            host.serverAction("pay the actual owned refinement volley "+f.mode.id(),p->{
                double before=HunterMana.current(p);
                host.check(f.source.refinementVolley(p)&&f.source.autonomousVolleys()==1,"The real owned source admitted one volley");
                f.volleyPaid=before-HunterMana.current(p);
                host.check(f.source.fundedActive()&&f.volleyPaid==Math.ceil(HunterMana.maximum(p)*.05),
                        "The four Standard nodes paid exactly one actual native five-percent volley price");
            });
            host.awaitCapture(prefix+"firing");
        }
        host.action("release the actual owned refinement through its command "+f.mode.id(),()->command(f.mode,"release"));
        host.serverAwait("the exact rendered refinement is retired "+f.mode.id(),p->f.source.isRemoved());
        host.serverAction("restore finite root and disposable preferences "+f.mode.id(),p->f.restore(host,p));
    }
    private static void denied(Host host,Fixture f,String prefix){
        host.serverAction("verify genuine native Authority denial for the selected profile",p->{
            host.check(!SansQualification.trueAuthority(p)&&!SansSustainedProfiles.select(p,Mode.AUTHORITY,true),
                    "The pinned native true Authority qualification remains unavailable");
            // A malicious stored preference must not make the real native cast free or eligible.
            var persisted=p.getPersistentData().getCompound("PlayerPersisted");var choices=persisted.getCompound("huntersgates_sans_refinements_v1");
            choices.putBoolean("authority",true);persisted.put("huntersgates_sans_refinements_v1",choices);p.getPersistentData().put("PlayerPersisted",persisted);
            double before=HunterMana.current(p);HunterAbilityRegistry.cast(p,f.ability.name());
            host.check(HunterMana.current(p)==before&&!AbilityCooldowns.isOnCooldown(p,"huntersgates",f.ability.id())
                    &&!SansCombatStates.authority(p)&&PowerCombat.activeConstructs(p)==0,
                    "Unavailable native Authority creates no paid source, mana debit, cooldown, or magic bonus");
            f.gateDenied=true;
        });
        host.action("show the observed native Authority profile result",()->Minecraft.getInstance().setScreen(new DeniedScreen()));
        host.captureScreen(prefix+"native_gate",f.ability.id(),()->f.gateDenied&&Minecraft.getInstance().screen instanceof DeniedScreen screen&&screen.frames>1,
                ()->Map.of("profile","authority","native_true_authority_available",false,"committed_casts",0,"mana_spent",0,
                        "cooldown_started",false,"reason","Pinned native Sans true Authority qualification is unavailable"));
        host.action("close the Authority qualification observation",()->Minecraft.getInstance().setScreen(null));
        host.serverAction("restore the original finite Authority fixture",p->f.restore(host,p));
    }
    private static void command(Mode mode,String action){Minecraft.getInstance().player.connection.sendCommand("huntersans refinement "+mode.id()+" "+action);}
    private static final class Fixture {
        final PowerCatalog.Ability ability;final Mode mode;
        CompoundTag priorPreferences,progression;String trial;double level,previousLevel;
        PowerFormationEntity source;volatile int sourceId=-1;volatile UUID sourceUuid;long started;
        volatile double admissionPaid,volleyPaid;volatile boolean gateDenied;volatile Map<String,Object> qualification=Map.of();
        Fixture(PowerCatalog.Ability ability){this.ability=ability;mode=SansSustainedProfiles.forRoot(ability.id());}
        void prepare(Host host,ServerPlayer p){
            PowerCombat.clear(p);var vars=vars(p);level=vars.Level;previousLevel=vars.prevLevel;
            requireNativeJob(p);progression=p.getData(PowerProfiles.CLASS_ADVANCEMENTS).copy();trial=p.getData(JudgmentStoreClientTestAccess.state().get());
            vars.Level=100;vars.prevLevel=100;
            if(mode==Mode.LEGION)qualification=SansClientQualificationFixture.prepareLegionRefinement(p);
            else qualification=Map.of("setup","synthetic_existing_gallery_mastery_and_level100","progression_playthrough",false);
            PowerProfiles.ensureAwakening(p);vars.Mana=HunterMana.maximum(p);vars.MP=vars.Mana;vars.syncPlayerVariables(p);
            net.solocraft.util.CooldownManager.set(p,"mana_refresh",12000);
            AbilityCooldowns.clear(p,"huntersgates",ability.id());
            SansAutomaticControls.configure(p,20,false);SansAutomaticControls.configureBones(p,false);
            SansBlasterProfiles.preferred(p,SansBlasterProfiles.Profile.STANDARD);SansBlasterProfiles.extended(p,false);SansBlasterProfiles.clearMix(p,ability.id());
            SansBlasterPlacement.mode(p,SansBlasterPlacement.Mode.PERSONAL);
            host.check(mode==Mode.AUTHORITY||SansSustainedProfiles.available(p,mode),"The disposable qualification fixture satisfies the real independent "+mode.id()+" gate");
        }
        void cast(Host host,ServerPlayer p){
            double before=HunterMana.current(p);var commits=new ArrayList<NativeCastCommits.Receipt>();
            try(var watch=NativeCastCommits.observe(p,20,commits::add).orElseThrow()){HunterAbilityRegistry.cast(p,ability.name());}
            var sources=p.serverLevel().getEntitiesOfClass(PowerFormationEntity.class,p.getBoundingBox().inflate(8),e->e.ownedBy(p)&&e.sourceAbility().equals(ability.id()));
            host.check(sources.size()==1&&commits.size()==1,"One actual native registry commit owns exactly one selected profile source");
            source=sources.getFirst();sourceId=source.getId();sourceUuid=source.getUUID();started=p.level().getGameTime();admissionPaid=before-HunterMana.current(p);
            host.check(source.refinementMode()==mode&&source.fundedActive()&&admissionPaid==commits.getFirst().paidAmount()
                    &&admissionPaid==HunterMana.cost(p,PowerAbilities.byId(ability.id()).cost()),"The selected profile retained the exact original native admission price");
        }
        boolean drawn(boolean firing){
            var mc=Minecraft.getInstance();if(mc.level==null||sourceUuid==null)return false;
            if(!(mc.level.getEntity(sourceId) instanceof PowerFormationEntity entity)||!entity.getUUID().equals(sourceUuid)||!entity.renderAdmitted()
                    ||entity.nodeCount()!=mode.nodes||entity.visualNodes().stream().noneMatch(PowerFormationEntity.Node::enabled))return false;
            return firing?entity.firingNodes()==4&&FamilyRenderAudit.inFrame(ability.id(),"formation_firing_4")
                    :entity.firingNodes()==0&&FamilyRenderAudit.inFrame(ability.id(),"formation_nodes_"+mode.nodes);
        }
        Map<String,Object> details(String phase){
            var entity=(PowerFormationEntity)Minecraft.getInstance().level.getEntity(sourceId);
            return Map.of("profile",mode.id(),"phase",phase,"native_source_uuid",sourceUuid.toString(),"native_admission_paid",admissionPaid,
                    "native_volley_paid",volleyPaid,"rendered_nodes",entity.nodeCount(),"rendered_firing_nodes",entity.firingNodes(),
                    "qualification_fixture",qualification,"production_draws",FamilyRenderAudit.snapshot().getOrDefault(ability.id(),Set.of()));
        }
        void restore(Host host,ServerPlayer p){
            PowerCombat.clear(p);p.getPersistentData().put("PlayerPersisted",priorPreferences.copy());
            p.setData(PowerProfiles.CLASS_ADVANCEMENTS,progression.copy());p.setData(JudgmentStoreClientTestAccess.state().get(),trial);
            var vars=vars(p);vars.Level=level;vars.prevLevel=previousLevel;
            // Restore the original source for the surrounding gallery's existing defensive checks.
            SansSustainedProfiles.select(p,mode,false);AbilityCooldowns.clear(p,"huntersgates",ability.id());
            vars.Mana=HunterMana.maximum(p);vars.MP=vars.Mana;vars.syncPlayerVariables(p);
            HunterAbilityRegistry.cast(p,ability.name());
            host.check(AbilityCooldowns.isOnCooldown(p,"huntersgates",ability.id()),"The original finite root remains native-castable after selected-source cleanup");
            p.getPersistentData().put("PlayerPersisted",priorPreferences.copy());net.solocraft.util.CooldownManager.set(p,"mana_refresh",0);
        }
        private static void requireNativeJob(ServerPlayer p){
            if(com.huntersandgates.classes.HunterAdvancements.definition(p).filter(job->job.id().equals("judgment")).isEmpty())
                throw new AssertionError("Selected refinement requires its actual earlier earned native Soul Warden job/claim");
        }
        private static SololevelingModVariables.PlayerVariables vars(ServerPlayer p){return p.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();}
    }
    private static final class DeniedScreen extends Screen {
        int frames;DeniedScreen(){super(Component.literal("Sans: True Authority refinement"));}
        public boolean isPauseScreen(){return false;}
        public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
            // Native Screen.render must blur its background before this receipt text.
            super.render(g,mouseX,mouseY,partial);
            frames++;g.fillGradient(0,0,width,height,0xff071525,0xff163248);int y=height/2-40;
            g.drawCenteredString(font,title,width/2,y,0xffe6f4ff);
            g.drawCenteredString(font,"Native Sans true Authority qualification is unavailable.",width/2,y+24,0xffffd88a);
            g.drawCenteredString(font,"Actual selected cast denied: no mana, cooldown, source, or bonus.",width/2,y+44,0xffb5d2c2);
            g.drawCenteredString(font,"The original learned finite skill remains available.",width/2,y+64,0xffb5d2c2);
        }
    }
}
