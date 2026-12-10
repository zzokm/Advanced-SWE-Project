package com.paylink.biller.catalog;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/billers")
public class BillerCatalogController {
    private final BillerCatalogService catalog;

    public BillerCatalogController(BillerCatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    public List<BillerSummary> listActive() {
        return catalog.listActive();
    }
}
