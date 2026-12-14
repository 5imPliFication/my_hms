package vn.hms.room;

/** Something other than a room (a stay, a guest) does not exist. Message is shown to the desk as-is (Vietnamese). */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }
}
