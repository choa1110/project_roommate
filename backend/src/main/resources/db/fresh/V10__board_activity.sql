CREATE TABLE board_activity (
    id BIGSERIAL PRIMARY KEY,
    author_id BIGINT NOT NULL REFERENCES member(id) ON DELETE CASCADE,
    free_id BIGINT REFERENCES free_post(id) ON DELETE CASCADE,
    post_id BIGINT REFERENCES post(id) ON DELETE CASCADE,
    house_id BIGINT REFERENCES house(id) ON DELETE CASCADE,
    body VARCHAR(500),
    liked BOOLEAN,
    CHECK (num_nonnulls(free_id, post_id, house_id) = 1),
    CHECK ((liked IS TRUE AND body IS NULL AND house_id IS NULL)
           OR (liked IS NULL AND body IS NOT NULL AND length(trim(body)) > 0)),
    UNIQUE (free_id, author_id, liked),
    UNIQUE (post_id, author_id, liked)
);
CREATE INDEX board_activity_house ON board_activity(house_id);
CREATE INDEX board_activity_author ON board_activity(author_id);
