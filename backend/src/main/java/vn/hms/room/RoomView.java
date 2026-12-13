package vn.hms.room;

import java.time.OffsetDateTime;

import vn.hms.HmsApplication;

/** A room as the board shows it; {@code stay} is the open stay, or null. */
public record RoomView(int number, int floor, RoomStatus status, OpenStay stay) {

    public record OpenStay(long id, StayType type, OffsetDateTime checkedInAt) {
    }

    static RoomView of(Room room, Stay openStay) {
        OpenStay stay = openStay == null ? null
                : new OpenStay(openStay.getId(), openStay.getType(),
                        openStay.getCheckedInAt().atZone(HmsApplication.ZONE).toOffsetDateTime());
        return new RoomView(room.getNumber(), room.getFloor(), room.getStatus(), stay);
    }
}
