CREATE TABLE chat_block (
 id BIGSERIAL PRIMARY KEY,
 owner_id BIGINT NOT NULL REFERENCES member(id) ON DELETE CASCADE,
 target_id BIGINT NOT NULL REFERENCES member(id) ON DELETE CASCADE,
 UNIQUE(owner_id,target_id), CHECK(owner_id <> target_id)
);
CREATE INDEX chat_block_target ON chat_block(target_id);
CREATE TABLE safety_report (
 id BIGSERIAL PRIMARY KEY,
 reporter_id BIGINT NOT NULL REFERENCES member(id),
 subject_id BIGINT NOT NULL REFERENCES member(id),
 kind VARCHAR(32) NOT NULL,
 resource_id BIGINT NOT NULL,
 reason VARCHAR(32) NOT NULL,
 created_at TIMESTAMP NOT NULL,
 reviewed_at TIMESTAMP,
 reviewer_id BIGINT REFERENCES member(id)
);
CREATE INDEX pending_reports ON safety_report(reviewed_at,id);
