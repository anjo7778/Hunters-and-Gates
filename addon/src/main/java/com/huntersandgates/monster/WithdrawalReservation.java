package com.huntersandgates.monster;

import java.util.Objects;
import java.util.UUID;

/** Actual measured health at withdrawal, retained until the native incident settles. */
public record WithdrawalReservation(UUID incident,double healthRatio){
    public WithdrawalReservation {
        Objects.requireNonNull(incident);
        if(!Double.isFinite(healthRatio)||healthRatio<=0||healthRatio>1)
            throw new IllegalArgumentException("Invalid withdrawn Hunter health");
    }
}
