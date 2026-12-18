package com.paylink.preview;

import com.paylink.notifications.inbox.WorkspaceSessions;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/preview")
public class PreviewController {

    private final PreviewSeedService previewSeedService;

    private final WorkspaceSessions sessions;

    public PreviewController(PreviewSeedService previewSeedService, WorkspaceSessions sessions) {
        this.previewSeedService = previewSeedService;
        this.sessions = sessions;
    }

    @GetMapping("/account")
    public PreviewAccountView account(HttpServletResponse response) {
        PreviewAccountView account = previewSeedService.getOrSeedAccount();
        response.setHeader("X-PayLink-Session", sessions.issue(PreviewSeedService.PREVIEW_CUSTOMER_ID));
        return account;
    }

    @PostMapping("/reset")
    public PreviewAccountView reset() {
        return previewSeedService.reseedPreviewWallet();
    }
}
