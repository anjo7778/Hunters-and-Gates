package com.huntersandgates.client.appearance;

import com.huntersandgates.appearance.GateInspection;
import java.util.Optional;

/** Read-only interface injected into the exact optional native screen. */
public interface NativeGateScreenSnapshot {
    Optional<GateInspection> huntersgates$disclosedGate();
}
