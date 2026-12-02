package com.huntersandgates.city.infrastructure;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/** Full modern-world consent is tied to one confirmed creation; it never upgrades an existing save. */
public final class NewWorldInfrastructureHandoff {
    private record Pending(Path world,UUID owner,boolean enabled){}
    private static final AtomicReference<Pending> PENDING=new AtomicReference<>();
    private NewWorldInfrastructureHandoff(){}
    public static void stage(Path world,UUID owner,boolean enabled){PENDING.set(new Pending(normalize(world),Objects.requireNonNull(owner),enabled));}
    public static Optional<Boolean> consume(Path world,UUID owner){var p=PENDING.getAndSet(null);return p!=null&&p.world.equals(normalize(world))&&p.owner.equals(owner)?Optional.of(p.enabled):Optional.empty();}
    public static void cancel(){PENDING.set(null);}
    private static Path normalize(Path path){return Objects.requireNonNull(path).toAbsolutePath().normalize();}
}
