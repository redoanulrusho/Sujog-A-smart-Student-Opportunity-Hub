package com.sujog.state;

import com.sujog.domain.ModerationStatus;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ModerationStatesTest {

    @Test
    void happyPathGoesSubmittedVerifiedPublishedExpired() {
        ModerationState s = ModerationStates.of(ModerationStatus.SUBMITTED);
        s = s.apply(ModerationAction.VERIFY);
        assertThat(s.status()).isEqualTo(ModerationStatus.VERIFIED);
        s = s.apply(ModerationAction.PUBLISH);
        assertThat(s.status()).isEqualTo(ModerationStatus.PUBLISHED);
        s = s.apply(ModerationAction.EXPIRE);
        assertThat(s.status()).isEqualTo(ModerationStatus.EXPIRED);
    }

    @Test
    void submittedCannotBePublishedDirectly() {
        assertThatThrownBy(() -> ModerationStates.of(ModerationStatus.SUBMITTED).apply(ModerationAction.PUBLISH))
                .isInstanceOf(IllegalTransitionException.class);
    }

    @Test
    void expiredIsFinal() {
        ModerationState expired = ModerationStates.of(ModerationStatus.EXPIRED);
        for (ModerationAction action : ModerationAction.values()) {
            assertThatThrownBy(() -> expired.apply(action)).isInstanceOf(IllegalTransitionException.class);
        }
    }

    @Test
    void submittedCanBeRejectedByExpiring() {
        assertThat(ModerationStates.of(ModerationStatus.SUBMITTED).apply(ModerationAction.EXPIRE).status())
                .isEqualTo(ModerationStatus.EXPIRED);
    }
}
