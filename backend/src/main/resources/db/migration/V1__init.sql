DROP TABLE IF EXISTS house CASCADE;
DROP TABLE IF EXISTS free_post CASCADE;
DROP TABLE IF EXISTS post CASCADE;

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
    campus VARCHAR(255),
    member_id BIGINT,
    created_date TIMESTAMP,
    modified_date TIMESTAMP,
    CONSTRAINT fk_free_post_member FOREIGN KEY (member_id) REFERENCES member (id)
)

CREATE TABLE house (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    house_type VARCHAR(50),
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
