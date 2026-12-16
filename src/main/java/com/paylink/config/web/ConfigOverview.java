package com.paylink.config.web;

import com.paylink.config.runtime.ConfigEntryView;
import com.paylink.config.runtime.ConfigKeyInfo;
import java.util.List;

/** The runtime values now set, and every setting an admin may change. */
public record ConfigOverview(List<ConfigEntryView> overrides, List<ConfigKeyInfo> editableKeys) {}
