-- Guests of a stay (E02b). Only full_name is required: the desk saves whatever it has.
-- Deleting a stay (cancelled check-in) deletes its guests; a checked-out stay keeps them.
CREATE TABLE guest (
    id              BIGSERIAL    PRIMARY KEY,
    stay_id         BIGINT       NOT NULL REFERENCES stay (id) ON DELETE CASCADE,
    id_type         VARCHAR(20)  CHECK (id_type IN ('CCCD', 'PASSPORT', 'OTHER')),
    id_number       VARCHAR(50),
    full_name       VARCHAR(200) NOT NULL,
    date_of_birth   DATE,
    place_of_birth  VARCHAR(200),
    gender          VARCHAR(10)  CHECK (gender IN ('MALE', 'FEMALE')),
    nationality     VARCHAR(100),
    home_address    VARCHAR(300),
    created_at      TIMESTAMPTZ  NOT NULL
);

CREATE INDEX guest_stay_id ON guest (stay_id);
