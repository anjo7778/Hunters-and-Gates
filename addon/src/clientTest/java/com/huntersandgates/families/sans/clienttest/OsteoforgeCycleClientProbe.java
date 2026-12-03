package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.client.FamilyRenderAudit;
import com.huntersandgates.families.sans.*;
import com.huntersandgates.test.client.extensions.FamilyClientProbe.Host;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.solocraft.api.HunterMana;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** Actual client command, native equipment snapshots and framebuffer evidence for every form. */
final class OsteoforgeCycleClientProbe {
    private static final String ID=OsteoforgeSkillRules.ID,PREFIX="probe_"+ID+"_";
    private ItemStack displaced;
    private UUID owner,source;
    private boolean wasVanilla;
    private double paidBalance;
    private long switchedAt;
    void beforeCast(Host host){
        host.serverAction("prepare native Osteoforge held-item acceptance",p->{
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
        host.serverAwait("actual paid Agony handoff",p->{
            var value=OsteoforgeManifestation.current(p).orElse(null);
            if(value==null||!value.manifested()||value.form().orElse(null)!=OsteoforgeNativeForms.Form.SPEAR)return false;
            source=value.getUUID();paidBalance=HunterMana.current(p);switchedAt=p.level().getGameTime();return true;
        });
        held(host,OsteoforgeNativeForms.Form.SPEAR,1);
        cycle(host,OsteoforgeNativeForms.Form.SPEAR,OsteoforgeNativeForms.Form.STAFF,1);
        held(host,OsteoforgeNativeForms.Form.STAFF,2);
        cycle(host,OsteoforgeNativeForms.Form.STAFF,OsteoforgeNativeForms.Form.ECLIPSE,2);
        held(host,OsteoforgeNativeForms.Form.ECLIPSE,3);
        cycle(host,OsteoforgeNativeForms.Form.ECLIPSE,OsteoforgeNativeForms.Form.SPEAR,3);
        held(host,OsteoforgeNativeForms.Form.SPEAR,4);
        host.serverAwait("native dismissal window",p->OsteoforgeNativeSwitchWindow.ready(p));
        host.action("dismiss real manifested weapon from client",()->command("dismiss",4));
        host.serverAwait("actual original hand item recovered",p->OsteoforgeManifestation.current(p).isEmpty()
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
    }
    private void held(Host host,OsteoforgeNativeForms.Form form,long generation){
        String key=PREFIX+"held_"+form.name().toLowerCase(Locale.ROOT)+"_"+generation;
        host.serverAwait("actual original weapon identity "+generation,p->{
            var current=OsteoforgeManifestation.current(p).orElse(null);
            if(current==null||!current.manifested()||!current.getUUID().equals(source)
                    ||current.generation()!=generation||current.form().orElse(null)!=form)return false;
            host.check(BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()).equals(form.itemId())
                    &&OsteoforgeNativeSnapshot.capture(p,form).isPresent(),
                    "Native provider and skill snapshot verified for "+form.name()+" generation "+generation);
            host.check(HunterMana.current(p)==paidBalance,"No additional native mana at held generation "+generation);
            switchedAt=p.level().getGameTime();return true;
        });
        host.armCasterFrameCapture(key,ID,()->clientRequest(form,generation).isPresent()
                    &&FamilyRenderAudit.inFrame(ID,"osteoforge_held_"+form.name().toLowerCase(Locale.ROOT))
                    &&(form!=OsteoforgeNativeForms.Form.ECLIPSE||FamilyRenderAudit.inFrame(ID,"osteoforge_eclipse_handle")),
                ()->details(form,generation,"held",null));
        host.awaitCapture(key);
    }
    private void cycle(Host host,OsteoforgeNativeForms.Form from,OsteoforgeNativeForms.Form to,long generation){
        String key=PREFIX+"morph_"+generation;
        host.serverAwait("native safe switch and request cooldown "+generation,p->
                p.level().getGameTime()>=switchedAt+6&&OsteoforgeNativeSwitchWindow.ready(p));
        host.armCasterFrameCapture(key,ID,()->clientRequest(from,generation).isPresent()&&FamilyRenderAudit.inFrame(ID,"osteoforge_morph"),
                ()->details(from,generation,"morph",to));
        host.action("send actual owner cycle command "+generation,()->command("cycle",generation));
        host.awaitCapture(key);
    }
    private Optional<OsteoforgeManifestation.Request> clientRequest(OsteoforgeNativeForms.Form form,long generation){
        var p=Minecraft.getInstance().player;if(p==null)return Optional.empty();
        return OsteoforgeManifestation.request(p.getMainHandItem()).filter(r->r.owner().equals(owner)
                &&r.source().equals(source)&&r.form()==form&&r.generation()==generation);
    }
    private Map<String,Object> details(OsteoforgeNativeForms.Form form,long generation,String phase,OsteoforgeNativeForms.Form to){
        var request=clientRequest(form,generation).orElseThrow();var p=Minecraft.getInstance().player;
        var fields=new LinkedHashMap<String,Object>();fields.put("owner",request.owner().toString());
        fields.put("source",request.source().toString());fields.put("generation",generation);
        fields.put("form",form.name());fields.put("phase",phase);
        fields.put("native_item",BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()).toString());
        if(to!=null)fields.put("to",to.name());
        return fields;
    }
    private void command(String action,long generation){
        var p=Minecraft.getInstance().player;
        var request=OsteoforgeManifestation.request(p.getMainHandItem()).filter(r->r.source().equals(source)
                &&r.owner().equals(owner)&&r.generation()==generation).orElseThrow();
        p.connection.sendCommand("hunterosteoforge "+action+" "+request.source()+" "+request.generation());
    }
}
