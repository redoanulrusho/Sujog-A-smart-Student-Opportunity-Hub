package com.sujog.state;

import com.sujog.domain.ModerationStatus;

import java.util.Set;

final class SubmittedState implements ModerationState {

    static final SubmittedState INSTANCE = new SubmittedState();

    private SubmittedState() {
    }

    @Override
    public ModerationStatus status() {
        return ModerationStatus.SUBMITTED;
    }

    @Override
    public Set<ModerationAction> allowedActions() {
        return Set.of(ModerationAction.VERIFY, ModerationAction.EXPIRE);
    }

    @Override
    public ModerationState next(ModerationAction action) {
        return action == ModerationAction.VERIFY ? VerifiedState.INSTANCE : ExpiredState.INSTANCE;
    }
}
