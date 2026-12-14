package vn.hms.room;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import vn.hms.guest.Guest;
import vn.hms.guest.GuestRepository;

@Service
public class RoomService {

    private final RoomRepository rooms;
    private final StayRepository stays;
    private final GuestRepository guests;
    private final Clock clock;

    public RoomService(RoomRepository rooms, StayRepository stays, GuestRepository guests, Clock clock) {
        this.rooms = rooms;
        this.stays = stays;
        this.guests = guests;
        this.clock = clock;
    }

    /** All reads share one snapshot, so a room's status always matches its open stay and its guests. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<RoomView> board() {
        Map<Integer, Stay> open = stays.findByCheckedOutAtIsNull().stream()
                .collect(Collectors.toMap(Stay::getRoomNumber, Function.identity()));
        Set<Long> openIds = open.values().stream().map(Stay::getId).collect(Collectors.toSet());
        Map<Long, List<Guest>> guestsByStay = openIds.isEmpty() ? Map.of()
                : guests.findByStayIdIn(openIds).stream().collect(Collectors.groupingBy(Guest::getStayId));
        return rooms.findAllByOrderByNumberAsc().stream()
                .map(room -> {
                    Stay stay = open.get(room.getNumber());
                    return RoomView.of(room, stay,
                            stay == null ? List.of() : guestsByStay.getOrDefault(stay.getId(), List.of()));
                })
                .toList();
    }

    @Transactional
    public RoomView checkIn(int number, StayType type) {
        Room room = lock(number);
        if (room.getStatus() != RoomStatus.READY) {
            throw new RoomConflictException(switch (room.getStatus()) {
                case OCCUPIED -> "Phòng " + number + " đang có khách.";
                case NEEDS_CLEANING -> "Phòng " + number + " chưa dọn xong.";
                default -> "Phòng " + number + " chưa sẵn sàng.";
            });
        }
        Stay stay = stays.saveAndFlush(new Stay(number, type, Instant.now(clock)));
        room.setStatus(RoomStatus.OCCUPIED);
        return RoomView.of(room, stay, List.of());
    }

    @Transactional
    public RoomView checkOut(int number) {
        Room room = lock(number);
        Stay stay = openStay(number);
        stay.checkOut(Instant.now(clock));
        room.setStatus(RoomStatus.NEEDS_CLEANING);
        return RoomView.of(room);
    }

    @Transactional
    public RoomView cancelCheckIn(int number) {
        Room room = lock(number);
        Stay stay = openStay(number);
        stays.delete(stay); // the database cascades the delete to the stay's guests
        room.setStatus(RoomStatus.READY);
        return RoomView.of(room);
    }

    @Transactional
    public RoomView markCleaned(int number) {
        Room room = lock(number);
        if (room.getStatus() != RoomStatus.NEEDS_CLEANING) {
            throw new RoomConflictException("Phòng " + number + " không cần dọn.");
        }
        room.setStatus(RoomStatus.READY);
        return RoomView.of(room);
    }

    private Room lock(int number) {
        return rooms.findForUpdate(number).orElseThrow(() -> new RoomNotFoundException(number));
    }

    private Stay openStay(int number) {
        return stays.findByRoomNumberAndCheckedOutAtIsNull(number)
                .orElseThrow(() -> new RoomConflictException("Phòng " + number + " không có khách."));
    }
}
