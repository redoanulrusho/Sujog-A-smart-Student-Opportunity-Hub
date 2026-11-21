package com.sujog.event;

import com.sujog.domain.ModerationStatus;

public record OpportunityStatusChanged(Long opportunityId, ModerationStatus from, ModerationStatus to, Long actorId) {
}
