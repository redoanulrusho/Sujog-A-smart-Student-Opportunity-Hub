package com.sujog.match;

import com.sujog.domain.Opportunity;
import com.sujog.domain.StudentProfile;

public interface MatchStrategy {

    Criterion evaluate(StudentProfile profile, Opportunity opportunity);
}
