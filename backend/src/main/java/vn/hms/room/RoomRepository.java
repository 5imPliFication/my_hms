package vn.hms.room;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface RoomRepository extends JpaRepository<Room, Integer> {

    List<Room> findAllByOrderByNumberAsc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Room r where r.number = :number")
    Optional<Room> findForUpdate(Integer number);
}
