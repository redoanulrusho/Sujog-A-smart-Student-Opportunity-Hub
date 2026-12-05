package com.sujog.state;

import com.sujog.domain.ModerationStatus;

public class IllegalTransitionException extends RuntimeException {

    public IllegalTransitionException(ModerationStatus from, ModerationAction action) {
        super("An opportunity that is " + from.name().toLowerCase() + " cannot be moved with " + action.name().toLowerCase());
    }
}
