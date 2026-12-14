package vn.hms.guest;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One person staying in a room. References its stay by id only (no JPA relationship on Stay). */
@Entity
@Table(name = "guest")
public class Guest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "stay_id", nullable = false, updatable = false)
    private Long stayId;

    @Enumerated(EnumType.STRING)
    @Column(name = "id_type")
    private IdType idType;

    @Column(name = "id_number")
    private String idNumber;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(name = "place_of_birth")
    private String placeOfBirth;

    @Enumerated(EnumType.STRING)
    private Gender gender;

    private String nationality;

    @Column(name = "home_address")
    private String homeAddress;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Guest() {
    }

    Guest(Long stayId, Instant createdAt) {
        this.stayId = stayId;
        this.createdAt = createdAt;
    }

    /** The single completeness rule: all 7 legally required ID fields are present (home address is optional). */
    public boolean isIdComplete() {
        return idType != null && idNumber != null && fullName != null && dateOfBirth != null
                && placeOfBirth != null && gender != null && nationality != null;
    }

    void update(GuestRequest r) {
        this.idType = r.idType();
        this.idNumber = r.idNumber();
        this.fullName = r.fullName();
        this.dateOfBirth = r.dateOfBirth();
        this.placeOfBirth = r.placeOfBirth();
        this.gender = r.gender();
        this.nationality = r.nationality();
        this.homeAddress = r.homeAddress();
    }

    public Long getId() {
        return id;
    }

    public Long getStayId() {
        return stayId;
    }

    public IdType getIdType() {
        return idType;
    }

    public String getIdNumber() {
        return idNumber;
    }

    public String getFullName() {
        return fullName;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public String getPlaceOfBirth() {
        return placeOfBirth;
    }

    public Gender getGender() {
        return gender;
    }

    public String getNationality() {
        return nationality;
    }

    public String getHomeAddress() {
        return homeAddress;
    }
}
