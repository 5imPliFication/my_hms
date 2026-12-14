package vn.hms.guest;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface GuestRepository extends JpaRepository<Guest, Long> {

    List<Guest> findByStayIdOrderByIdAsc(Long stayId);

    List<Guest> findByStayIdIn(Collection<Long> stayIds);

    Optional<Guest> findByIdAndStayId(Long id, Long stayId);
}
