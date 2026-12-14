package vn.hms.room;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    public record CheckInRequest(
            @NotNull(message = "Vui lòng chọn loại thuê: theo giờ hoặc qua đêm.") StayType type) {
    }

    private final RoomService service;

    public RoomController(RoomService service) {
        this.service = service;
    }

    @GetMapping
    public List<RoomView> board() {
        return service.board();
    }

    @PostMapping("/{number}/check-in")
    public RoomView checkIn(@PathVariable int number, @Valid @RequestBody CheckInRequest request) {
        return service.checkIn(number, request.type());
    }

    @PostMapping("/{number}/check-out")
    public RoomView checkOut(@PathVariable int number) {
        return service.checkOut(number);
    }

    @PostMapping("/{number}/clean")
    public RoomView markCleaned(@PathVariable int number) {
        return service.markCleaned(number);
    }

    @PostMapping("/{number}/cancel-check-in")
    public RoomView cancelCheckIn(@PathVariable int number) {
        return service.cancelCheckIn(number);
    }
}
