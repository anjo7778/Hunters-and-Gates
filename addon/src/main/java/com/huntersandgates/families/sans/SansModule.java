package com.huntersandgates.families.sans;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.FamilyModule;
import net.minecraft.world.entity.LivingEntity;

/** Family-local cosmetics; native skill/resource/progression owners are unchanged. */
public final class SansModule implements FamilyModule {
    public String familyId(){return "sans";}
    public void register(Registrar registrar){}
    @Override public void bootstrap(net.neoforged.bus.api.IEventBus bus){SansCastMotions.register(bus);com.huntersandgates.appearance.SansEyeStateNetwork.bootstrap(bus);}
    @Override public void afterExecution(LivingEntity actor,PowerCatalog.Ability ability){SansCastMotions.start(actor,ability);}
    @Override public void clearFeedback(LivingEntity actor){SansCastMotions.clear(actor);}
}
