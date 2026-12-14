package vn.hms.guest;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/stays/{stayId}/guests")
public class GuestController {

    private final GuestService service;

    public GuestController(GuestService service) {
        this.service = service;
    }

    @GetMapping
    public List<GuestView> list(@PathVariable long stayId) {
        return service.list(stayId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GuestView add(@PathVariable long stayId, @Valid @RequestBody GuestRequest request) {
        return service.add(stayId, request);
    }

    @PutMapping("/{guestId}")
    public GuestView update(@PathVariable long stayId, @PathVariable long guestId,
            @Valid @RequestBody GuestRequest request) {
        return service.update(stayId, guestId, request);
    }

    @DeleteMapping("/{guestId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable long stayId, @PathVariable long guestId) {
        service.remove(stayId, guestId);
    }
}
