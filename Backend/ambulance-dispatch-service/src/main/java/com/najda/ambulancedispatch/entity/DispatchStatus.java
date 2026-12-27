package com.najda.ambulancedispatch.entity;

public enum DispatchStatus {
    ASSIGNED,
    EN_ROUTE,
    ON_SITE,
    TRANSPORTING,
    AT_HOSPITAL,
    COMPLETED,
    CANCELLED;

    public boolean isActive() {
        return this != COMPLETED && this != CANCELLED;
    }

    public boolean canTransitionTo(DispatchStatus target) {
        return switch (this) {
            case ASSIGNED -> target == EN_ROUTE || target == ON_SITE || target == CANCELLED;
            case EN_ROUTE -> target == ON_SITE || target == CANCELLED;
            case ON_SITE -> target == TRANSPORTING || target == COMPLETED || target == CANCELLED;
            case TRANSPORTING -> target == AT_HOSPITAL || target == CANCELLED;
            case AT_HOSPITAL -> target == COMPLETED;
            case COMPLETED, CANCELLED -> false;
        };
    }
}
