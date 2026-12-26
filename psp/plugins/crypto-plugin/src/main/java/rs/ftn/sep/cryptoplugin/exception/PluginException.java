package rs.ftn.sep.cryptoplugin.exception;

import org.springframework.http.HttpStatus;

public class PluginException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public PluginException(HttpStatus status, String code) {
        super(code);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
