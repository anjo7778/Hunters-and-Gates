package com.huntersandgates.test;

import fr.saruki.slrdungeons.content.Landmarks;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Development-only observation and explicit exception injection around the
 * original builder. This class is not packaged in the production addon. */
public final class NativeLandmarkTestControl {
    public interface Observer {
        void build(ServerLevel level, BlockPos base, Landmarks.Kind kind, Runnable original);
        void levelTick(Runnable original);
    }

    private static final AtomicReference<Observer> OBSERVER = new AtomicReference<>();
    private NativeLandmarkTestControl() {}

    public static void install(Observer observer) {
        if (!OBSERVER.compareAndSet(null, observer)) throw new IllegalStateException("A landmark regression is already active");
    }

    public static void remove(Observer observer) { OBSERVER.compareAndSet(observer, null); }

    public static void build(ServerLevel level, BlockPos base, Landmarks.Kind kind, Runnable original) {
        Observer observer = OBSERVER.get();
        if (observer == null) original.run();
        else observer.build(level, base, kind, original);
    }

    public static void levelTick(Runnable original) {
        Observer observer = OBSERVER.get();
        if (observer == null) original.run();
        else observer.levelTick(original);
    }
}
