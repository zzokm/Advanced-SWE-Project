package com.paylink.preview;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/preview")
public class PreviewController {

    private final PreviewSeedService previewSeedService;

    public PreviewController(PreviewSeedService previewSeedService) {
        this.previewSeedService = previewSeedService;
    }

    @GetMapping("/account")
    public PreviewAccountView account() {
        return previewSeedService.getOrSeedAccount();
    }

    @PostMapping("/reset")
    public PreviewAccountView reset() {
        return previewSeedService.reseedPreviewWallet();
    }
}
