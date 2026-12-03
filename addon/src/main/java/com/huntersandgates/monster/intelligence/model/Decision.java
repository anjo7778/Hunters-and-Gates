package com.huntersandgates.monster.intelligence.model;

import java.util.Objects;
import java.util.UUID;

/** An intent only: native owners perform movement, payment, damage and completion. */
public record Decision(TacticalContext.Action action, UUID targetId, double confidence,
        int reactionTicks, String reason) {
    public Decision {
        Objects.requireNonNull(action);Objects.requireNonNull(reason);
        if(!Double.isFinite(confidence)||confidence<0||confidence>1||reactionTicks<0||reactionTicks>100
                ||reason.isBlank()||reason.length()>160)throw new IllegalArgumentException("Invalid decision");
    }
}
