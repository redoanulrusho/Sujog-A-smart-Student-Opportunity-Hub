package com.sujog.state;

import com.sujog.domain.ModerationStatus;

import java.util.Set;

final class VerifiedState implements ModerationState {

    static final VerifiedState INSTANCE = new VerifiedState();

    private VerifiedState() {
    }

    @Override
    public ModerationStatus status() {
        return ModerationStatus.VERIFIED;
    }

    @Override
    public Set<ModerationAction> allowedActions() {
        return Set.of(ModerationAction.PUBLISH, ModerationAction.EXPIRE);
    }

    @Override
    public ModerationState next(ModerationAction action) {
        return action == ModerationAction.PUBLISH ? PublishedState.INSTANCE : ExpiredState.INSTANCE;
    }
}
