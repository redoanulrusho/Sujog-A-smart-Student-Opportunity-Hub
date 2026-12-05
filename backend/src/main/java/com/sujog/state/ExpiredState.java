package com.sujog.state;

import com.sujog.domain.ModerationStatus;

import java.util.Set;

final class ExpiredState implements ModerationState {

    static final ExpiredState INSTANCE = new ExpiredState();

    private ExpiredState() {
    }

    @Override
    public ModerationStatus status() {
        return ModerationStatus.EXPIRED;
    }

    @Override
    public Set<ModerationAction> allowedActions() {
        return Set.of();
    }

    @Override
    public ModerationState next(ModerationAction action) {
        throw new IllegalTransitionException(status(), action);
    }
}
