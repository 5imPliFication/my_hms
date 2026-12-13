package vn.hms.room;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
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

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    ApiError badRoomNumber(MethodArgumentTypeMismatchException e) {
        return new ApiError("Không tìm thấy phòng.");
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentNotValidException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    ApiError badRequest(Exception e) {
        return new ApiError("Vui lòng chọn loại thuê: theo giờ hoặc qua đêm.");
    }
}
