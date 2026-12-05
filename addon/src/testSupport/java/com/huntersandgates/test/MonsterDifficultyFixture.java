package com.huntersandgates.test;

import com.huntersandgates.monster.MonsterSocietyState;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

/** Disclosed historical schema-two preconditions for producer component tests, never a live roster setter. */
public final class MonsterDifficultyFixture {
    public static MonsterSocietyState historical(long seed, MonsterSocietyState.Species species,
            MonsterSocietyState.Region home, long day, int workers, int guards, int stock, int habitat, int development) {
        var original = new MonsterSocietyState(seed, 0); var colony = original.found(home, species, 0);
        try {
            var bytes = new ByteArrayOutputStream();
            try (var out = new DataOutputStream(bytes)) {
                out.writeInt(2); out.writeLong(seed); out.writeLong(day); out.writeBoolean(false); out.writeInt(1);
                out.writeInt(home.x()); out.writeInt(home.z()); out.writeUTF(species.name());
                out.writeLong(colony.id().getMostSignificantBits()); out.writeLong(colony.id().getLeastSignificantBits());
                out.writeLong(0); out.writeLong(day); out.writeInt(1); out.writeInt(workers); out.writeInt(guards); out.writeInt(0);
                out.writeInt(stock); out.writeInt(habitat); out.writeInt(development);
                out.writeLong(colony.id().getMostSignificantBits()); out.writeLong(colony.id().getLeastSignificantBits());
                out.writeInt(0); out.writeLong(0); out.writeLong(0); out.writeLong(-1); out.writeBoolean(false);
            }
            return MonsterSocietyState.decode(bytes.toByteArray());
        } catch (IOException impossible) { throw new UncheckedIOException(impossible); }
    }
    public static void advance(MonsterSocietyState state, long day, boolean growth) {
        int calls = 0;
        while (state.completedDay() < day) {
            if (++calls > 8_192 || state.advance(day, MonsterSocietyState.MAX_VISITS, growth) == 0)
                throw new AssertionError("Original bounded ecology did not finish its requested component-test days");
        }
    }
    private MonsterDifficultyFixture() {}
}
