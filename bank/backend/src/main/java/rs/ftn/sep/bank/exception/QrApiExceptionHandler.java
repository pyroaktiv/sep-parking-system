package rs.ftn.sep.bank.exception;

import java.util.Map;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import rs.ftn.sep.bank.controller.MobileController;
import rs.ftn.sep.bank.controller.QrPageController;

@RestControllerAdvice(assignableTypes = {MobileController.class, QrPageController.class})
@Order(Ordered.HIGHEST_PRECEDENCE)
public class QrApiExceptionHandler {

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> status(ResponseStatusException e) {
        String code = e.getReason() == null ? HttpStatus.valueOf(e.getStatusCode().value()).name() : e.getReason();
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("error", code));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> invalid() {
        return ResponseEntity.badRequest().body(Map.of("error", "INVALID_REQUEST"));
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<Map<String, String>> concurrent() {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", "CONCURRENT_UPDATE"));
    }
}
