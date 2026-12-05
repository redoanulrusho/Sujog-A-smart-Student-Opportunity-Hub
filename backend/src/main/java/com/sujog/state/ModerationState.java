package com.sujog.state;

import com.sujog.domain.ModerationStatus;

import java.util.Set;

public interface ModerationState {

    ModerationStatus status();

    Set<ModerationAction> allowedActions();

    ModerationState next(ModerationAction action);

    default ModerationState apply(ModerationAction action) {
        if (!allowedActions().contains(action)) {
            throw new IllegalTransitionException(status(), action);
        }
        return next(action);
    }
}
