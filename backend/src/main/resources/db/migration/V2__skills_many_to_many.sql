CREATE TABLE skills (
    id         BIGSERIAL PRIMARY KEY,
    name       VARCHAR(80) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_skills_name ON skills (lower(name));

CREATE TABLE opportunity_skills (
    opportunity_id BIGINT NOT NULL REFERENCES opportunities (id) ON DELETE CASCADE,
    skill_id       BIGINT NOT NULL REFERENCES skills (id) ON DELETE CASCADE,
    PRIMARY KEY (opportunity_id, skill_id)
);
CREATE INDEX ix_opportunity_skills_skill ON opportunity_skills (skill_id);

CREATE TABLE profile_skills (
    user_id  BIGINT NOT NULL REFERENCES student_profiles (user_id) ON DELETE CASCADE,
    skill_id BIGINT NOT NULL REFERENCES skills (id) ON DELETE CASCADE,
    PRIMARY KEY (user_id, skill_id)
);
CREATE INDEX ix_profile_skills_skill ON profile_skills (skill_id);

INSERT INTO skills (name)
SELECT DISTINCT ON (lower(trim(s))) trim(s)
FROM (SELECT unnest(string_to_array(required_skills, ',')) AS s FROM opportunities
      UNION ALL
      SELECT unnest(string_to_array(skills, ',')) FROM student_profiles) raw
WHERE trim(s) <> ''
ORDER BY lower(trim(s)), trim(s);

INSERT INTO opportunity_skills (opportunity_id, skill_id)
SELECT DISTINCT o.id, k.id
FROM opportunities o
         CROSS JOIN LATERAL unnest(string_to_array(o.required_skills, ',')) AS s
         JOIN skills k ON lower(k.name) = lower(trim(s));

INSERT INTO profile_skills (user_id, skill_id)
SELECT DISTINCT p.user_id, k.id
FROM student_profiles p
         CROSS JOIN LATERAL unnest(string_to_array(p.skills, ',')) AS s
         JOIN skills k ON lower(k.name) = lower(trim(s));
