package vn.hms.room;

public class RoomNotFoundException extends RuntimeException {
    public RoomNotFoundException(int number) {
        super("Không tìm thấy phòng " + number + ".");
    }
}
