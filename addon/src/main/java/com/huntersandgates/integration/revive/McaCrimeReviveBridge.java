package com.huntersandgates.integration.revive;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.attachment.AttachmentType;

/** Optional adapter for one reviewed upstream read API. Never creates or changes bleeding state. */
public final class McaCrimeReviveBridge {
    private record Binding(AttachmentType<?> bleeding, Method isBleeding) {}
    private static volatile boolean inspected;
    private static volatile Binding resolved;
    private static volatile boolean readFailed;

    private McaCrimeReviveBridge() {}

    public static boolean available() { return binding() != null && !readFailed; }

    /** Empty retains the unmodified donor result for absent or unreviewed integrations. */
    public static Optional<Boolean> readExistingDowned(LivingEntity entity) {
        if (!(entity instanceof ServerPlayer player) || !player.server.isSameThread()) return Optional.empty();
        Binding binding = binding();
        if (binding == null || readFailed) return Optional.empty();
        // isBleeding() calls the upstream getBleeding(), which creates an
        // attachment if absent. Guard that call with the real native type.
        if (!player.hasData(binding.bleeding())) return Optional.of(false);
        try {
            return Optional.of((Boolean) binding.isBleeding().invoke(null, player));
        } catch (ReflectiveOperationException | ClassCastException error) {
            readFailed = true;
            com.mojang.logging.LogUtils.getLogger().warn(
                    "Reviewed MCA Crime downed-state read failed; retaining the upstream adapter result", error);
            return Optional.empty();
        }
    }

    private static synchronized Binding binding() {
        if (inspected) return resolved;
        ModList mods = ModList.get();
        if (mods == null) return null;
        inspected = true;
        if (McaCrimeRevivePins.IDS.stream().anyMatch(id -> !mods.isLoaded(id))) return null;
        try {
            for (String id : McaCrimeRevivePins.IDS) {
                String version = mods.getModContainerById(id).orElseThrow().getModInfo().getVersion().toString();
                if (!McaCrimeRevivePins.reviewed(id, version, mods.getModFileById(id).getFile().getFilePath())) return null;
            }
            Class<?> nativeOwner = Class.forName("team.creative.playerrevive.PlayerRevive");
            var field = nativeOwner.getField("BLEEDING");
            if (!Modifier.isStatic(field.getModifiers()) || !(field.get(null) instanceof Supplier<?> supplier)
                    || !(supplier.get() instanceof AttachmentType<?> type)) return null;
            Method reader = Class.forName("team.creative.playerrevive.server.PlayerReviveServer")
                    .getMethod("isBleeding", Player.class);
            if (!Modifier.isStatic(reader.getModifiers()) || reader.getReturnType() != boolean.class) return null;
            resolved = new Binding(type, reader);
            com.mojang.logging.LogUtils.getLogger().info(
                    "Hunters & Gates read-only PlayerRevive 2.1.3 downed adapter ready for MCA Crime 0.7.9; upstream probe diagnostics retained");
            return resolved;
        } catch (Exception error) {
            com.mojang.logging.LogUtils.getLogger().warn(
                    "Cannot bind reviewed MCA Crime downed-state read; retaining upstream behavior", error);
            return null;
        }
    }
}
