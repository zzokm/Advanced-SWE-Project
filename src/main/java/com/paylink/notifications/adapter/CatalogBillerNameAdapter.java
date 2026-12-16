package com.paylink.notifications.adapter;

import com.paylink.biller.catalog.BillerCatalogService;
import com.paylink.notifications.port.BillerNameLookupPort;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Resolves biller display names from the Biller Catalog module. */
@Component
public class CatalogBillerNameAdapter implements BillerNameLookupPort {

    private final BillerCatalogService billerCatalog;

    public CatalogBillerNameAdapter(BillerCatalogService billerCatalog) {
        this.billerCatalog = billerCatalog;
    }

    @Override
    public String nameOf(UUID billerId) {
        return billerCatalog
                .findNameById(billerId)
                .orElseGet(() -> "biller " + billerId.toString().substring(0, 8));
    }
}
