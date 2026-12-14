package vn.hms.guest;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.hms.room.NotFoundException;
import vn.hms.room.RoomConflictException;
import vn.hms.room.Stay;
import vn.hms.room.StayRepository;

@Service
public class GuestService {

    static final String STAY_NOT_FOUND = "Không tìm thấy lượt thuê.";
    static final String STAY_CLOSED = "Phòng đã trả, không sửa được thông tin khách.";
    static final String GUEST_NOT_FOUND = "Không tìm thấy khách.";

    private final GuestRepository guests;
    private final StayRepository stays;
    private final Clock clock;

    public GuestService(GuestRepository guests, StayRepository stays, Clock clock) {
        this.guests = guests;
        this.stays = stays;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<GuestView> list(long stayId) {
        if (!stays.existsById(stayId)) {
            throw new NotFoundException(STAY_NOT_FOUND);
        }
        return guests.findByStayIdOrderByIdAsc(stayId).stream().map(GuestView::of).toList();
    }

    @Transactional
    public GuestView add(long stayId, GuestRequest request) {
        lockOpenStay(stayId);
        Guest guest = new Guest(stayId, Instant.now(clock));
        guest.update(request);
        return GuestView.of(guests.saveAndFlush(guest));
    }

    @Transactional
    public GuestView update(long stayId, long guestId, GuestRequest request) {
        lockOpenStay(stayId);
        Guest guest = find(stayId, guestId);
        guest.update(request);
        return GuestView.of(guests.saveAndFlush(guest));
    }

    @Transactional
    public void remove(long stayId, long guestId) {
        lockOpenStay(stayId);
        guests.delete(find(stayId, guestId));
    }

    /** Row-locks the stay so a concurrent check-out or cancel waits for (or wins over) this change. */
    private void lockOpenStay(long stayId) {
        Stay stay = stays.findForUpdate(stayId).orElseThrow(() -> new NotFoundException(STAY_NOT_FOUND));
        if (stay.getCheckedOutAt() != null) {
            throw new RoomConflictException(STAY_CLOSED);
        }
    }

    private Guest find(long stayId, long guestId) {
        return guests.findByIdAndStayId(guestId, stayId).orElseThrow(() -> new NotFoundException(GUEST_NOT_FOUND));
    }
}
