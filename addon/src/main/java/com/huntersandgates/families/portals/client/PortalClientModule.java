package com.huntersandgates.families.portals.client;

import com.huntersandgates.client.extensions.FamilyClientModule;
import com.huntersandgates.families.portals.PortalModule;

public final class PortalClientModule implements FamilyClientModule {
    @Override public String familyId() { return "portals"; }
    @Override public void register(Registrar registrar) { registrar.renderer(PortalModule.GRAPH,PortalRenderer::new); }
}
