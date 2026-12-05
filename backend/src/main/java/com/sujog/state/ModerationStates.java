package com.sujog.state;

import com.sujog.domain.ModerationStatus;

public final class ModerationStates {

    private ModerationStates() {
    }

    public static ModerationState of(ModerationStatus status) {
        return switch (status) {
            case SUBMITTED -> SubmittedState.INSTANCE;
            case VERIFIED -> VerifiedState.INSTANCE;
            case PUBLISHED -> PublishedState.INSTANCE;
            case EXPIRED -> ExpiredState.INSTANCE;
        };
    }
}
