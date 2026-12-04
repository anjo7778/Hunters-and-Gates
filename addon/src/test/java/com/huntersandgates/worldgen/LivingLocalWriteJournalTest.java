package com.huntersandgates.worldgen;

import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

/** Directory force is qualified on Linux only; Windows remains an explicit gate. */
@EnabledOnOs(OS.LINUX)
class LivingLocalWriteJournalTest {
    @Test
    void nativeFilesystemProtocolAndWorkerHandoff() throws IOException {
        LivingLocalWriteJournalSmoke.main(new String[0]);
    }
}
