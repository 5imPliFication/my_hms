package vn.hms.room;

import java.time.OffsetDateTime;
import java.util.List;

import vn.hms.HmsApplication;
import vn.hms.guest.Guest;

/** A room as the board shows it; {@code stay} is the open stay, or null. */
public record RoomView(int number, int floor, RoomStatus status, OpenStay stay) {

    /**
     * {@code guestInfoMissing}: an overnight stay with no guest, or with a guest lacking any of the 7 ID fields.
     * Always false for hourly stays.
     */
    public record OpenStay(long id, StayType type, OffsetDateTime checkedInAt, int guestCount,
            boolean guestInfoMissing) {
    }

    static RoomView of(Room room, Stay openStay, List<Guest> guests) {
        OpenStay stay = openStay == null ? null
                : new OpenStay(openStay.getId(), openStay.getType(),
                        openStay.getCheckedInAt().atZone(HmsApplication.ZONE).toOffsetDateTime(),
                        guests.size(),
                        openStay.getType() == StayType.OVERNIGHT
                                && (guests.isEmpty() || !guests.stream().allMatch(Guest::isIdComplete)));
        return new RoomView(room.getNumber(), room.getFloor(), room.getStatus(), stay);
    }

    static RoomView of(Room room) {
        return of(room, null, List.of());
    }
}
