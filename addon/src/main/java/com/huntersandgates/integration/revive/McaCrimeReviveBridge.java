package com.huntersandgates.integration.revive;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.slf4j.LoggerFactory;

/**
 * Read existing PlayerRevive state for the pinned MCA Crime query. No attachment
 * allocation, native progression, rescue, timer, restraint or death mutation.
 */
public final class McaCrimeReviveBridge {
    private static final String CRIME = "mcacrime", REVIVE = "playerrevive";
    private static final String CRIME_HASH = "a6f39f95c9c937ee880dbab47bf3553509872f2c57d1e5844f5fba63b47bc8f3";
    private static final String REVIVE_HASH = "1699b7e1767b6b41a1e7a40241c67de0d82432d3052a70e8d8f3ee3d3f9568fa";
    private McaCrimeReviveBridge() {}

    private record Binding(Supplier<?> attachment, Class<?> bleedingType, Method isBleeding,
                           ModConfigSpec spec, ModConfigSpec.BooleanValue enabled) {}
    private static final class Native {
        static final Binding binding = resolve();
    }

    private static boolean exact(String id, String version, long size, String hash)
            throws IOException, NoSuchAlgorithmException {
        var mods = ModList.get();
        if (mods == null) return false;
        var container = mods.getModContainerById(id);
        var file = mods.getModFileById(id);
        if (container.isEmpty() || file == null || !version.equals(container.get().getModInfo().getVersion().toString()))
            return false;
        Path path = file.getFile().getFilePath();
        if (!Files.isRegularFile(path) || Files.isSymbolicLink(path) || Files.size(path) != size) return false;
        var digest = MessageDigest.getInstance("SHA-256");
        long total = 0;
        try (var input = Files.newInputStream(path)) {
            byte[] bytes = new byte[65536];
            for (int n; (n = input.read(bytes)) != -1;) {
                total += n;
                if (total > size) return false;
                digest.update(bytes, 0, n);
            }
        }
        return total == size && hash.equals(HexFormat.of().formatHex(digest.digest()));
    }

    private static Binding resolve() {
        try {
            if (!exact(CRIME,"0.7.9",3455953L,CRIME_HASH)
                    || !exact(REVIVE,"2.1.3",5307904L,REVIVE_HASH)) return null;
            ClassLoader loader = McaCrimeReviveBridge.class.getClassLoader();
            var playerRevive = Class.forName("team.creative.playerrevive.PlayerRevive",false,loader);
            var bleeding = Class.forName("team.creative.playerrevive.api.IBleeding",false,loader);
            var method = bleeding.getMethod("isBleeding");
            if (method.getReturnType()!=boolean.class || !bleeding.isInterface()) return null;
            var config = Class.forName("dev.otectus.mcacrime.McaCrimeConfig",false,loader);
            var spec = config.getField("COMMON_SPEC").get(null);
            var common = config.getField("COMMON").get(null);
            var enabled = common.getClass().getField("optionalAdaptersEnabled").get(common);
            var supplier = playerRevive.getField("BLEEDING").get(null);
            if (!(supplier instanceof Supplier<?> nativeSupplier)
                    || !(spec instanceof ModConfigSpec nativeSpec)
                    || !(enabled instanceof ModConfigSpec.BooleanValue flag)) return null;
            LoggerFactory.getLogger(McaCrimeReviveBridge.class).info(
                    "HG pinned MCA Crime/PlayerRevive read-only attachment adapter bound");
            return new Binding(nativeSupplier,bleeding,method,nativeSpec,flag);
        } catch (ReflectiveOperationException|IOException|NoSuchAlgorithmException|RuntimeException|LinkageError failure) {
            LoggerFactory.getLogger(McaCrimeReviveBridge.class).warn(
                    "HG revive adapter unavailable; preserve original MCA Crime behavior",failure);
            return null;
        }
    }

    public static boolean supported() { return Native.binding != null; }

    /** Empty leaves the donor method in control; a disabled configured adapter is false. */
    public static Optional<Boolean> downed(LivingEntity subject) {
        Binding binding = Native.binding;
        if (binding == null) return Optional.empty();
        try {
            if (!binding.spec().isLoaded()) return Optional.empty();
            if (!binding.enabled().get()) return Optional.of(false);
            if (!(subject instanceof Player player)) return Optional.of(false);
            Object value = binding.attachment().get();
            if (!(value instanceof AttachmentType<?> type)) return Optional.empty();
            // hasData must precede getData. The upstream getter creates the attachment.
            if (!player.hasData(type)) return Optional.of(false);
            Object existing = player.getData(type);
            if (!binding.bleedingType().isInstance(existing)) return Optional.empty();
            return Optional.of(Boolean.TRUE.equals(binding.isBleeding().invoke(existing)));
        } catch (ReflectiveOperationException|RuntimeException|LinkageError unavailable) {
            return Optional.empty();
        }
    }
}
