package vn.hms.guest;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

/** A guest as the desk typed it. Text is trimmed and blank becomes null; only the full name is required. */
public record GuestRequest(
        IdType idType,
        @Size(max = 50, message = "Số giấy tờ quá dài.") String idNumber,
        @NotBlank(message = "Vui lòng nhập họ tên khách.")
        @Size(max = 200, message = "Họ tên quá dài.") String fullName,
        @PastOrPresent(message = "Ngày sinh không được ở tương lai.") LocalDate dateOfBirth,
        @Size(max = 200, message = "Nơi sinh quá dài.") String placeOfBirth,
        Gender gender,
        @Size(max = 100, message = "Quốc tịch quá dài.") String nationality,
        @Size(max = 300, message = "Địa chỉ quá dài.") String homeAddress) {

    public GuestRequest {
        idNumber = clean(idNumber);
        fullName = clean(fullName);
        placeOfBirth = clean(placeOfBirth);
        nationality = clean(nationality);
        homeAddress = clean(homeAddress);
    }

    private static String clean(String s) {
        if (s == null) {
            return null;
        }
        String t = s.strip();
        return t.isEmpty() ? null : t;
    }
}
