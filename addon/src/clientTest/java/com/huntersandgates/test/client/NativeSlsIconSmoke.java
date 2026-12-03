package com.huntersandgates.test.client;

import java.lang.reflect.Method;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import com.huntersandgates.client.appearance.SystemIcons;
import com.huntersandgates.client.appearance.SlsSkillIconBridge;
import com.huntersandgates.appearance.SlsIconPin;
import com.huntersandgates.platform.PowerCatalog;

/** Calls the real loaded SLS resolver, not a mocked or parallel lookup. */
final class NativeSlsIconSmoke {
    static final List<String> IDS=List.of("bone_barrage","shortcut","gaster_blaster",
            "lightning_mantle","arc_lightning","spirit_arsenal","kinetic_release");
    private NativeSlsIconSmoke(){}
    private static Method lookup;
    static ResourceLocation resolve(String name){
        try{
            if(lookup==null)lookup=Class.forName("com.nexs.sls.slr.SLRSkillIcons").getMethod("texture",String.class);
            return (ResourceLocation)lookup.invoke(null,name);
        }catch(ReflectiveOperationException error){throw new IllegalStateException("Native SLS resolver unavailable",error);}
    }
    static Map<String,Object> verify(){
        String version=ModList.get().getModContainerById("sls").orElseThrow().getModInfo().getVersion().toString();
        check(version.equals(SlsIconPin.METADATA_VERSION),"Wrong pinned SLS metadata version: "+version);
        check(SlsSkillIconBridge.isSupported(),"Runtime SLS JAR does not match its verified byte pin");
        var resolved=new LinkedHashSet<String>();
        var manager=Minecraft.getInstance().getResourceManager();
        for(String id:IDS){
            var ability=PowerCatalog.get().abilities().get(id);
            check(ability!=null,"Missing contributed skill: "+id);
            var expected=SystemIcons.nativeSkillTexture(ability.name()).orElseThrow();
            var actual=resolve(ability.name());
            check(actual.equals(expected)&&manager.getResource(actual).isPresent(),"Native SLS did not resolve original artwork: "+id+" / "+actual);
            check(resolved.add(actual.toString()),"Native contributed icons collided");
        }
        // Names deliberately outside our exact catalog must continue through
        // native SLS. Include a real donor skill and an unknown-name pair.
        var donor=resolve("Flame Weaving");
        var unknown=resolve("HG Unregistered Icon Probe");
        var another=resolve("HG Another Unregistered Icon Probe");
        check(donor.getNamespace().equals("sololeveling")&&manager.getResource(donor).isPresent(),"Native donor artwork changed");
        check(unknown.getNamespace().equals("sololeveling")&&manager.getResource(unknown).isPresent()
                &&unknown.equals(another)&&!unknown.equals(donor),"Native fallback behavior changed");
        return Map.of("version",version,"release",SlsIconPin.RELEASE,"jar_sha256",SlsIconPin.SHA256,
                "resolved_skills",resolved.size(),"donor_preserved",true,
                "unknown_fallback_preserved",true,"textures",List.copyOf(resolved));
    }
    private static void check(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
}
