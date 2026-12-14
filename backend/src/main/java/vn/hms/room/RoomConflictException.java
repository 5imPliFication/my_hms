package vn.hms.room;

/** The requested action does not fit the room's current state. Message is shown to the desk as-is (Vietnamese). */
public class RoomConflictException extends RuntimeException {
    public RoomConflictException(String message) {
        super(message);
    }
}
