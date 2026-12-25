package com.rarecandy.essentials.kits;

import java.math.BigDecimal;

public enum KitClaimState {
    AVAILABLE,
    ON_COOLDOWN,
    ONE_TIME_CLAIMED,
    LOCKED_PERMISSION,
    INSUFFICIENT_FUNDS;

    public record Evaluation(
            KitClaimState state,
            long remainingSeconds,
            BigDecimal cost,
            String currency
    ) {
        public boolean isAvailable() {
            return state == AVAILABLE;
        }
    }
}
