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