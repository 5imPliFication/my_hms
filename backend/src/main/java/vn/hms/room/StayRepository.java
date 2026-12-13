package vn.hms.room;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StayRepository extends JpaRepository<Stay, Long> {

    List<Stay> findByCheckedOutAtIsNull();

    Optional<Stay> findByRoomNumberAndCheckedOutAtIsNull(Integer roomNumber);
}
