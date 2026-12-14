package vn.hms.guest;

import java.time.LocalDate;

public record GuestView(long id, IdType idType, String idNumber, String fullName, LocalDate dateOfBirth,
        String placeOfBirth, Gender gender, String nationality, String homeAddress, boolean idComplete) {

    static GuestView of(Guest g) {
        return new GuestView(g.getId(), g.getIdType(), g.getIdNumber(), g.getFullName(), g.getDateOfBirth(),
                g.getPlaceOfBirth(), g.getGender(), g.getNationality(), g.getHomeAddress(), g.isIdComplete());
    }
}
