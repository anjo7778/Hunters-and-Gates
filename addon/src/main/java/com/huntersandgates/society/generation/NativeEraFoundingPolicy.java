package com.huntersandgates.society.generation;

import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.ModList;

/** Read-only projection of the existing native save owner, with no second era state. */
public final class NativeEraFoundingPolicy {
    private NativeEraFoundingPolicy() {}

    public static Optional<EraFoundingPolicy> configured(MinecraftServer server) {
        if (server == null || !ModList.get().isLoaded("hunter_society")) return Optional.empty();
        if (!server.isSameThread()) throw new IllegalStateException("Founding policy requires server thread");
        return Owner.configured(server);
    }

    private static final class Owner {
        private static Optional<EraFoundingPolicy> configured(MinecraftServer server) {
            var data = com.huntersandgates.society.SocietyServices.nativeData(server);
            var saved = ((SocietyGenerationCarrier) (Object) data).hg$getGenerationSnapshot();
            return saved.status() == SocietyGenerationStorage.Status.CONFIGURED
                    ? Optional.ofNullable(saved.settings().eraPolicy()) : Optional.empty();
        }
    }
}
