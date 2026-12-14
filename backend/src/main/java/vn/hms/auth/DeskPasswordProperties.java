package vn.hms.auth;

import jakarta.validation.constraints.NotBlank;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** The shared desk password. Startup fails when it is blank. */
@Validated
@ConfigurationProperties("hms")
public record DeskPasswordProperties(
        @NotBlank(message = "must be set: start the app with the HMS_DESK_PASSWORD environment variable")
        String deskPassword) {

    /** Never print the password. */
    @Override
    public String toString() {
        return "DeskPasswordProperties[deskPassword=***]";
    }
}
