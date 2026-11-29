package rs.ftn.sep.parking.controller;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import rs.ftn.sep.parking.dto.SessionResponse;
import rs.ftn.sep.parking.service.SessionService;

@RestController
@RequestMapping("/api/sessions")
@RequiredArgsConstructor
public class SessionController {

    private final SessionService sessionService;

    @GetMapping("/active")
    public List<SessionResponse> findActive(@AuthenticationPrincipal UUID userId) {
        return sessionService.findActive(userId).stream().map(SessionResponse::from).toList();
    }
}
