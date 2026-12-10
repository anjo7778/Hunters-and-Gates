package com.huntersandgates.families.destruction.client;

import com.huntersandgates.client.extensions.FamilyClientModule;
import com.huntersandgates.families.destruction.DestructionModule;
import net.minecraft.client.renderer.entity.NoopRenderer;

/** The canonical controller emits the existing networked charge and breath geometry. */
public final class DestructionClientModule implements FamilyClientModule {
    public String familyId() { return "destruction"; }
    public void register(Registrar registrar) { registrar.renderer(DestructionModule.BREATH, NoopRenderer::new); }
}
