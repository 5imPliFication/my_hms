package vn.hms.room;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "room")
public class Room {

    @Id
    private Integer number;

    @Column(nullable = false)
    private int floor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RoomStatus status;

    protected Room() {
    }

    public Integer getNumber() {
        return number;
    }

    public int getFloor() {
        return floor;
    }

    public RoomStatus getStatus() {
        return status;
    }

    void setStatus(RoomStatus status) {
        this.status = status;
    }
}
