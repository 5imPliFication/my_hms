CREATE TABLE room (
    number  INTEGER     PRIMARY KEY,
    floor   INTEGER     NOT NULL,
    status  VARCHAR(20) NOT NULL CHECK (status IN ('READY', 'OCCUPIED', 'NEEDS_CLEANING'))
);

CREATE TABLE stay (
    id              BIGSERIAL   PRIMARY KEY,
    room_number     INTEGER     NOT NULL REFERENCES room (number),
    type            VARCHAR(20) NOT NULL CHECK (type IN ('HOURLY', 'OVERNIGHT')),
    checked_in_at   TIMESTAMPTZ NOT NULL,
    checked_out_at  TIMESTAMPTZ,
    CHECK (checked_out_at IS NULL OR checked_out_at >= checked_in_at)
);

-- At most one open stay per room.
CREATE UNIQUE INDEX stay_one_open_per_room ON stay (room_number) WHERE checked_out_at IS NULL;

INSERT INTO room (number, floor, status) VALUES
    (201, 2, 'READY'), (202, 2, 'READY'), (203, 2, 'READY'),
    (301, 3, 'READY'), (302, 3, 'READY'), (303, 3, 'READY'),
    (401, 4, 'READY'), (402, 4, 'READY'), (403, 4, 'READY');
