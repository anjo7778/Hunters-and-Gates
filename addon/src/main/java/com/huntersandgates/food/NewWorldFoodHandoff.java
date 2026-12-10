package com.huntersandgates.food;

import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/** A confirmed creation draft belongs to one owner and one exact world directory. */
public final class NewWorldFoodHandoff {
    private record Draft(Path world, UUID owner, FoodSettings settings) {}
    private static final AtomicReference<Draft> PENDING=new AtomicReference<>();
    private NewWorldFoodHandoff() {}
    public static void stage(Path world, UUID owner, FoodSettings settings) {
        PENDING.set(new Draft(world.toAbsolutePath().normalize(), java.util.Objects.requireNonNull(owner),
                java.util.Objects.requireNonNull(settings)));
    }
    public static Optional<FoodSettings> consume(Path world, UUID owner) {
        Draft value=PENDING.getAndSet(null);
        return value!=null && value.owner().equals(owner) && value.world().equals(world.toAbsolutePath().normalize())
                ? Optional.of(value.settings()) : Optional.empty();
    }
    public static void cancel() { PENDING.set(null); }
}
