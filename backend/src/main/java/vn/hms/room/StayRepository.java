package vn.hms.room;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface StayRepository extends JpaRepository<Stay, Long> {

    List<Stay> findByCheckedOutAtIsNull();

    Optional<Stay> findByRoomNumberAndCheckedOutAtIsNull(Integer roomNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Stay s where s.id = :id")
    Optional<Stay> findForUpdate(Long id);
}
