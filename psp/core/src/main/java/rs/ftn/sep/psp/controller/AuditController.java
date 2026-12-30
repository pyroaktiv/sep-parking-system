package rs.ftn.sep.psp.controller;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import rs.ftn.sep.psp.dto.AuditPage;
import rs.ftn.sep.psp.model.AuditLog;
import rs.ftn.sep.psp.repository.AuditLogRepository;

@RestController
@RequestMapping("/api/admin/audit")
@RequiredArgsConstructor
public class AuditController {

    private static final int PAGE_SIZE = 50;

    private final AuditLogRepository auditLogs;

    @GetMapping
    public AuditPage page(@RequestParam(defaultValue = "") String action, @RequestParam(defaultValue = "") String outcome,
            @RequestParam(defaultValue = "0") int page) {
        int index = Math.max(0, page);
        Slice<AuditLog> slice = auditLogs.search(action, outcome, PageRequest.of(index, PAGE_SIZE));
        return new AuditPage(slice.map(AuditPage.Entry::from).getContent(), index, slice.hasNext());
    }

    @GetMapping("/actions")
    public List<String> actions() {
        return auditLogs.findActions();
    }
}
