package vn.hms.room;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class ApiExceptionHandler {

    public record ApiError(String message) {
    }

    @ExceptionHandler(RoomConflictException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    ApiError conflict(RoomConflictException e) {
        return new ApiError(e.getMessage());
    }

    /** Safety net for races the room lock did not catch (e.g. the one-open-stay index). */
    @ExceptionHandler({DataIntegrityViolationException.class, PessimisticLockingFailureException.class})
    @ResponseStatus(HttpStatus.CONFLICT)
    ApiError concurrent(RuntimeException e) {
        return new ApiError("Phòng vừa được cập nhật. Vui lòng thử lại.");
    }

    @ExceptionHandler(RoomNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    ApiError notFound(RoomNotFoundException e) {
        return new ApiError(e.getMessage());
    }

    @ExceptionHandler(NotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    ApiError notFound(NotFoundException e) {
        return new ApiError(e.getMessage());
    }

    /** A non-numeric id in the path. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    ApiError badPathId(MethodArgumentTypeMismatchException e) {
        return new ApiError("number".equals(e.getName()) ? "Không tìm thấy phòng." : "Không tìm thấy.");
    }

    /** The message comes from the failing constraint's Vietnamese {@code message}. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    ApiError invalid(MethodArgumentNotValidException e) {
        FieldError field = e.getBindingResult().getFieldError();
        return new ApiError(field != null && field.getDefaultMessage() != null
                ? field.getDefaultMessage() : INVALID);
    }

    /** Malformed JSON, an unknown enum value or an unparseable date. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    ApiError unreadable(HttpMessageNotReadableException e) {
        return new ApiError(INVALID);
    }

    static final String INVALID = "Dữ liệu không hợp lệ. Vui lòng kiểm tra lại.";
}
