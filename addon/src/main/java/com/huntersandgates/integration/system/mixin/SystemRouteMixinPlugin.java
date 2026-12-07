package com.huntersandgates.integration.system.mixin;

import com.huntersandgates.integration.system.PinnedSystemRoute;
import com.huntersandgates.integration.system.SystemRouteOrder;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Inert for missing, changed or structurally incompatible original donors. */
public final class SystemRouteMixinPlugin implements IMixinConfigPlugin{
    private static final String TARGET="fr.saruki.slrdungeons.client.SystemTakeover";
    private static final String MIXIN="com.huntersandgates.integration.system.mixin.SystemRouteAnchorMixin";
    private SystemRouteOrder.Plan plan;
    private static Path path(String id){
        var mods=FMLLoader.getLoadingModList();
        if(mods==null)return null;
        var file=mods.getModFileById(id);
        return file==null?null:file.getFile().getFilePath();
    }
    public void onLoad(String name){
        try{
            var slr=path("sololeveling");var sls=path("sls");var dungeon=path("slrdungeons");
            if(slr!=null&&sls!=null&&dungeon!=null)plan=PinnedSystemRoute.inspect(slr,sls,dungeon);
        }catch(java.io.IOException|RuntimeException unsupported){
            LoggerFactory.getLogger(SystemRouteMixinPlugin.class).warn("HG native System order unchanged: pinned subscriber contract unavailable",unsupported);
            plan=null;
        }
    }
    public boolean shouldApplyMixin(String target,String mixin){return plan!=null&&TARGET.equals(target)&&MIXIN.equals(mixin);}
    public String getRefMapperConfig(){return null;}
    public void acceptTargets(Set<String> mine,Set<String> others){}
    public List<String> getMixins(){return null;}
    public void preApply(String target,ClassNode node,String mixin,IMixinInfo info){}
    public void postApply(String target,ClassNode node,String mixin,IMixinInfo info){
        if(!shouldApplyMixin(target,mixin))return;
        SystemRouteOrder.apply(node,plan);
        LoggerFactory.getLogger(SystemRouteMixinPlugin.class).info("HG_SLR_SYSTEM_ORDER sls={} dungeon={} before={} after={}",
                plan.sls().name(),plan.dungeon().name(),plan.dungeon().priority(),plan.replacement());
    }
}
