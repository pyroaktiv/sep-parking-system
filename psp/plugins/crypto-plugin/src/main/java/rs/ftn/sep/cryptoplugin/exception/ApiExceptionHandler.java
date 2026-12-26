package rs.ftn.sep.cryptoplugin.exception;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(PluginException.class)
    public ResponseEntity<Map<String, String>> handle(PluginException e) {
        return ResponseEntity.status(e.getStatus()).body(Map.of("error", e.getCode()));
    }
}
