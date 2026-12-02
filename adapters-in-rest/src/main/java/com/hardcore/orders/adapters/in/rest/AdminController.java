package com.hardcore.orders.adapters.in.rest;

import com.hardcore.orders.application.port.in.ReplayDeadLetters;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Operational endpoints. {@code POST /admin/dlq/replay} moves parked messages from the DLQ back into
 * the main flow once the underlying cause is fixed. Each replay is recorded in the audit trail.
 */
@RestController
@RequestMapping("/admin/dlq")
public class AdminController {

    private final ReplayDeadLetters replayDeadLetters;

    public AdminController(ReplayDeadLetters replayDeadLetters) {
        this.replayDeadLetters = replayDeadLetters;
    }

    @PostMapping("/replay")
    public ReplayResponse replay(@RequestParam(defaultValue = "100") int max) {
        return new ReplayResponse(replayDeadLetters.replay(max));
    }

    public record ReplayResponse(int replayed) {}
}
