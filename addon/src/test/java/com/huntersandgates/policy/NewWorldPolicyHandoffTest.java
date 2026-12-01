package com.huntersandgates.policy;

import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class NewWorldPolicyHandoffTest {
    private static final UUID OWNER = new UUID(7, 11);
    private static final Path WORLD = Path.of("isolated-policy-test", "new-world");
    @AfterEach void clear() { NewWorldPolicyHandoff.cancel(); }

    @Test void confirmedCreationDraftIsConsumedOnlyOnceByItsExactOwnerAndWorld() {
        var policy = PowerPolicy.defaults();
        NewWorldPolicyHandoff.stage(WORLD, OWNER, policy);
        assertEquals(policy, NewWorldPolicyHandoff.consume(WORLD.toAbsolutePath().normalize(), OWNER).orElseThrow());
        assertTrue(NewWorldPolicyHandoff.consume(WORLD, OWNER).isEmpty());
        NewWorldPolicyHandoff.stage(WORLD, OWNER, policy);
        assertTrue(NewWorldPolicyHandoff.consume(WORLD.resolveSibling("another-world"), OWNER).isEmpty());
        assertTrue(NewWorldPolicyHandoff.consume(WORLD, OWNER).isEmpty(), "A mismatched attempt cannot leave a draft for a later world");
    }

    @Test void wrongIdentityOrCancelCannotLeakDraftIntoLaterStartup() {
        var policy = PowerPolicy.defaults();
        NewWorldPolicyHandoff.stage(WORLD, OWNER, policy);
        assertTrue(NewWorldPolicyHandoff.consume(WORLD, new UUID(7, 12)).isEmpty());
        assertTrue(NewWorldPolicyHandoff.consume(WORLD, OWNER).isEmpty());
        NewWorldPolicyHandoff.stage(WORLD, OWNER, policy);
        NewWorldPolicyHandoff.cancel();
        assertTrue(NewWorldPolicyHandoff.consume(WORLD, OWNER).isEmpty());
    }
}
