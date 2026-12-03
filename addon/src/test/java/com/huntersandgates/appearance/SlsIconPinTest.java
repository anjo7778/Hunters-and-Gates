package com.huntersandgates.appearance;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SlsIconPinTest {
    @TempDir Path folder;
    @Test void wrongOrMissingJarNeverEnablesAdapter() throws Exception{
        Path jar=folder.resolve("sls-1.2.2.jar");
        assertFalse(SlsIconPin.matches("1.2.0",jar));
        assertFalse(SlsIconPin.matches("1.2.0",null));
        Files.write(jar,new byte[]{1,2,3});
        assertFalse(SlsIconPin.matches("1.2.0",jar));
        Files.write(jar,new byte[SlsIconPin.SIZE]);
        assertFalse(SlsIconPin.matches("1.2.0",jar));
        assertFalse(SlsIconPin.matches("1.2.2",jar));
        assertFalse(SlsIconPin.matches("1.3.0",jar));
        assertFalse(SlsIconPin.matches(null,jar));
        assertFalse(SlsIconPin.matches("1.2.0",folder));
    }
}
