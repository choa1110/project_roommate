ALTER TABLE house ADD COLUMN like_count INT DEFAULT 0;

CREATE TABLE house_like (
    id BIGSERIAL PRIMARY KEY,
    member_id BIGINT,
    house_id BIGINT,
    created_date TIMESTAMP,
    CONSTRAINT fk_house_like_member FOREIGN KEY (member_id) REFERENCES member (id),
    CONSTRAINT fk_house_like_house FOREIGN KEY (house_id) REFERENCES house (id) ON DELETE CASCADE
);