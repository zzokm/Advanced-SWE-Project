package com.paylink.biller.catalog;


public record BillerSummary(String code, String name, String protocol, boolean active,
                            java.util.ArrayList<ServiceSummary> services) {
    public record ServiceSummary(String name, String serviceType, String minimumAmount,
                                 String maximumAmount, java.util.ArrayList<InputField> requiredInputFields) { }

    public record InputField(String name, String label, boolean required) { }
}
