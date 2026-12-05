package com.sujog.state;

import com.sujog.domain.ModerationStatus;

import java.util.Set;

final class PublishedState implements ModerationState {

    static final PublishedState INSTANCE = new PublishedState();

    private PublishedState() {
    }

    @Override
    public ModerationStatus status() {
        return ModerationStatus.PUBLISHED;
    }

    @Override
    public Set<ModerationAction> allowedActions() {
        return Set.of(ModerationAction.EXPIRE);
    }

    @Override
    public ModerationState next(ModerationAction action) {
        return ExpiredState.INSTANCE;
    }
}
