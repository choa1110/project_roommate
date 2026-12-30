-- New, empty PostgreSQL databases only.
CREATE TABLE member (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    name VARCHAR(255) NOT NULL,
    provider VARCHAR(255) NOT NULL,
    provider_id VARCHAR(255) NOT NULL,
    gender VARCHAR(255),
    campus VARCHAR(255),
    UNIQUE(provider, provider_id)
);

CREATE TABLE post (
  id BIGSERIAL PRIMARY KEY,
  title VARCHAR(255) NOT NULL,
  content TEXT,
  campus VARCHAR(255),
  location VARCHAR(255),
  rent INT,
  deposit INT,
  move_in_date VARCHAR(50),
  smoking_ok BOOLEAN,
  gender VARCHAR(50),
  member_id BIGINT,
  created_date TIMESTAMP,
  modified_date TIMESTAMP,
  CONSTRAINT fk_post_member FOREIGN KEY (member_id) REFERENCES member (id)
);

CREATE TABLE free_post (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    content TEXT,
    gender VARCHAR(255),
    campus VARCHAR(255),
    member_id BIGINT,
    created_date TIMESTAMP,
    modified_date TIMESTAMP,
    CONSTRAINT fk_free_post_member FOREIGN KEY (member_id) REFERENCES member (id)
);

CREATE TABLE house (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    house_type VARCHAR(255),
    video_url VARCHAR(1024),
    video_status VARCHAR(50) NOT NULL DEFAULT 'NONE',
    rent INT,
    deposit INT,
    address VARCHAR(255),
    area DOUBLE PRECISION,
    rooms INT,
    available_from VARCHAR(50),
    campus VARCHAR(255),
    member_id BIGINT,
    created_date TIMESTAMP,
    modified_date TIMESTAMP,
    CONSTRAINT fk_house_member FOREIGN KEY (member_id) REFERENCES member (id)
);

ALTER TABLE house ADD COLUMN like_count INT NOT NULL DEFAULT 0;

CREATE TABLE house_like (
    id BIGSERIAL PRIMARY KEY,
    member_id BIGINT,
    house_id BIGINT,
    created_date TIMESTAMP,
    CONSTRAINT fk_house_like_member FOREIGN KEY (member_id) REFERENCES member (id),
    CONSTRAINT fk_house_like_house FOREIGN KEY (house_id) REFERENCES house (id) ON DELETE CASCADE
);
CREATE TABLE chat_room (
       id BIGSERIAL PRIMARY KEY,
       post_id BIGINT NOT NULL,
       post_type VARCHAR(50) NOT NULL,
       seller_id BIGINT NOT NULL,
       buyer_id BIGINT NOT NULL,
       created_date TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

       CONSTRAINT fk_chatroom_seller FOREIGN KEY (seller_id) REFERENCES member (id),
       CONSTRAINT fk_chatroom_buyer FOREIGN KEY (buyer_id) REFERENCES member (id)
);

CREATE TABLE chat_message (
      id BIGSERIAL PRIMARY KEY,
      chat_room_id BIGINT NOT NULL,
      sender_id BIGINT NOT NULL,
      message TEXT NOT NULL,
      is_read BOOLEAN DEFAULT FALSE,
      created_date TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

      CONSTRAINT fk_msg_room FOREIGN KEY (chat_room_id) REFERENCES chat_room (id) ON DELETE CASCADE,
      CONSTRAINT fk_msg_sender FOREIGN KEY (sender_id) REFERENCES member (id)
);
CREATE UNIQUE INDEX uq_house_like ON house_like (house_id, member_id);
CREATE UNIQUE INDEX uq_room ON chat_room (post_type, post_id, buyer_id, seller_id);
CREATE INDEX idx_room_messages ON chat_message (chat_room_id, id);
CREATE INDEX idx_seller ON chat_room (seller_id);
CREATE INDEX idx_buyer ON chat_room (buyer_id);
