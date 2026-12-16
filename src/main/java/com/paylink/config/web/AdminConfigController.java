package com.paylink.config.web;

import com.paylink.config.RequiresRole;
import com.paylink.config.Role;
import com.paylink.config.runtime.ConfigEntryView;
import com.paylink.config.runtime.ConfigKeys;
import com.paylink.config.runtime.RuntimeConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Runtime configuration of fees, limits, velocity rules and promotion dates (FR-24). Admin only. */
@RestController
@RequestMapping("/api/v1/admin/config")
@RequiresRole(Role.ADMIN)
@Tag(name = "Admin", description = "Runtime configuration and reports. Admin only.")
public class AdminConfigController {

    private final RuntimeConfigService config;

    public AdminConfigController(RuntimeConfigService config) {
        this.config = config;
    }

    @Operation(
            summary = "List runtime values and editable settings",
            description = "Shows the values changed at runtime and every setting that can be changed.")
    @GetMapping
    public ConfigOverview overview() {
        return new ConfigOverview(config.overrides(), ConfigKeys.info());
    }

    @Operation(
            summary = "Change a setting at runtime",
            description =
                    "Applies to the next calculation without a restart. A value that does not fit the"
                            + " setting or a missing reason returns 400. The change is audited with the"
                            + " old and new value.")
    @PutMapping("/{key:.+}")
    public ConfigEntryView update(
            @PathVariable String key, @RequestBody(required = false) ConfigUpdateRequest request) {
        return config.update(
                key,
                request == null ? null : request.value(),
                request == null ? null : request.reason());
    }

    @Operation(
            summary = "Reset a setting to the value from the configuration files",
            description = "Returns 404 when the setting has no runtime value. The reason is required.")
    @DeleteMapping("/{key:.+}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reset(@PathVariable String key, @RequestParam(required = false) String reason) {
        config.reset(key, reason);
    }
}
