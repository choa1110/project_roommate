ALTER TABLE member ADD COLUMN session_version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE member ADD COLUMN suspended BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE member ADD COLUMN suspension_reason VARCHAR(32);
ALTER TABLE member ADD COLUMN suspended_at TIMESTAMP;
ALTER TABLE member ADD COLUMN suspended_by BIGINT REFERENCES member(id);
CREATE INDEX suspended_members ON member(suspended, id);
