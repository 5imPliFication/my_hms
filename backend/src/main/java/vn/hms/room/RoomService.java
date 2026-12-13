package vn.hms.room;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RoomService {

    private final RoomRepository rooms;
    private final StayRepository stays;
    private final Clock clock;

    public RoomService(RoomRepository rooms, StayRepository stays, Clock clock) {
        this.rooms = rooms;
        this.stays = stays;
        this.clock = clock;
    }

    /** Both reads share one snapshot, so a room's status always matches its open stay. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<RoomView> board() {
        Map<Integer, Stay> open = stays.findByCheckedOutAtIsNull().stream()
                .collect(Collectors.toMap(Stay::getRoomNumber, Function.identity()));
        return rooms.findAllByOrderByNumberAsc().stream()
                .map(room -> RoomView.of(room, open.get(room.getNumber())))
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
        return RoomView.of(room, stay);
    }

    @Transactional
    public RoomView checkOut(int number) {
        Room room = lock(number);
        Stay stay = openStay(number);
        stay.checkOut(Instant.now(clock));
        room.setStatus(RoomStatus.NEEDS_CLEANING);
        return RoomView.of(room, null);
    }

    @Transactional
    public RoomView cancelCheckIn(int number) {
        Room room = lock(number);
        Stay stay = openStay(number);
        stays.delete(stay);
        room.setStatus(RoomStatus.READY);
        return RoomView.of(room, null);
    }

    @Transactional
    public RoomView markCleaned(int number) {
        Room room = lock(number);
        if (room.getStatus() != RoomStatus.NEEDS_CLEANING) {
            throw new RoomConflictException("Phòng " + number + " không cần dọn.");
        }
        room.setStatus(RoomStatus.READY);
        return RoomView.of(room, null);
    }

    private Room lock(int number) {
        return rooms.findForUpdate(number).orElseThrow(() -> new RoomNotFoundException(number));
    }

    private Stay openStay(int number) {
        return stays.findByRoomNumberAndCheckedOutAtIsNull(number)
                .orElseThrow(() -> new RoomConflictException("Phòng " + number + " không có khách."));
    }
}
