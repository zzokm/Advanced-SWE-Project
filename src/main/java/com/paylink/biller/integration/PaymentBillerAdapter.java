package com.paylink.biller.integration;

import com.paylink.biller.catalog.BillerCatalogService;
import com.paylink.biller.catalog.BillerCatalogService.BillerServiceDetails;
import com.paylink.biller.catalog.BillerCatalogService.ServiceInputField;
import com.paylink.payment.port.BillInquiryPort;
import com.paylink.payment.port.BillInquiryPort.InquiryResult;
import com.paylink.payment.port.BillerGatewayPort;
import com.paylink.payment.port.BillerGatewayPort.BillerPaymentResult;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

/** Bridges the UUID-based payment ports to the active catalog and protocol-specific gateways. */
@Component
@ConditionalOnProperty(name = "paylink.billers.integration.enabled", havingValue = "true")
public class PaymentBillerAdapter implements BillerGatewayPort, BillInquiryPort {
    private final BillerCatalogService catalog;
    private final BillerGatewayFactory gateways;

    public PaymentBillerAdapter(BillerCatalogService catalog, BillerGatewayFactory gateways) {
        this.catalog = catalog;
        this.gateways = gateways;
    }

    @Override
    public BillerPaymentResult submitPayment(UUID billerId, String reference, BigDecimal amount) {
        throw new IllegalArgumentException("A service id and validated biller input are required");
    }

    @Override
    public void validatePayment(UUID billerId, UUID serviceId, BigDecimal amount, Map<String, String> customerInput) {
        BillerServiceDetails service = activeService(billerId, serviceId);
        validateAmount(service, amount);
        validatedInput(service, customerInput, null);
        gateways.get(service.billerCode());
    }

    @Override
    public BillerPaymentResult submitPayment(
            UUID billerId, UUID serviceId, String reference, BigDecimal amount,
            Map<String, String> customerInput) {
        BillerServiceDetails service = activeService(billerId, serviceId);
        validateAmount(service, amount);
        Map<String, String> input = validatedInput(service, customerInput, null);
        BillerGateway gateway = gateways.get(service.billerCode());
        try {
            return paymentResult(gateway.pay(reference, amount, input));
        } catch (BillerTimeoutException exception) {
            return BillerPaymentResult.timeout(exception.failureCode().name(), exception.getMessage());
        } catch (BillerGatewayException exception) {
            // Without a definitive refusal, retain the hold and leave the result indeterminate.
            return BillerPaymentResult.timeout(exception.failureCode().name(), exception.getMessage());
        } catch (RuntimeException exception) {
            // Any unclassified adapter failure is indeterminate; releasing a hold could double-spend.
            return BillerPaymentResult.timeout(
                    BillerFailureCode.BILLER_ERROR.name(), BillerFailureCode.BILLER_ERROR.customerMessage());
        }
    }

    @Override
    public BillerPaymentResult queryStatus(UUID billerId, String reference) {
        String billerCode = catalog.findCodeById(billerId)
                .orElseThrow(() -> new BillerNotFoundException("Unknown biller id"));
        try {
            return statusResult(gateways.get(billerCode).queryStatus(reference));
        } catch (BillerTimeoutException exception) {
            return BillerPaymentResult.timeout(exception.failureCode().name(), exception.getMessage());
        } catch (BillerGatewayException exception) {
            return BillerPaymentResult.timeout(exception.failureCode().name(), exception.getMessage());
        } catch (RuntimeException exception) {
            return BillerPaymentResult.timeout(
                    BillerFailureCode.BILLER_ERROR.name(), BillerFailureCode.BILLER_ERROR.customerMessage());
        }
    }

    @Override
    public InquiryResult inquire(UUID billerId, UUID serviceId, String customerReference) {
        return inquire(billerId, serviceId, customerReference, Map.of());
    }

    @Override
    public InquiryResult inquire(
            UUID billerId, UUID serviceId, String customerReference, Map<String, String> customerInput) {
        BillerServiceDetails service = activeService(billerId, serviceId);
        Map<String, String> input = validatedInput(service, customerInput, customerReference);
        try {
            if ("TOPUPNET".equalsIgnoreCase(service.billerCode()) && input.containsKey("amount")) {
                BigDecimal requested = new BigDecimal(input.get("amount"));
                if (requested.compareTo(service.minimumAmount()) < 0
                        || requested.compareTo(service.maximumAmount()) > 0) {
                    throw new BillerInputValidationException(
                            "Amount must be between "
                                    + service.minimumAmount().toPlainString()
                                    + " EGP and "
                                    + service.maximumAmount().toPlainString()
                                    + " EGP.");
                }
            }
            BillerGateway.InquiryResult result = gateways.get(service.billerCode()).inquire(input);
            if (result == null || result.amount() == null || result.amount().scale() > 2
                    || result.amount().signum() <= 0
                    || result.amount().compareTo(service.minimumAmount()) < 0
                    || result.amount().compareTo(service.maximumAmount()) > 0) {
                return InquiryResult.failure("The biller returned an amount outside the configured service range.");
            }
            return InquiryResult.success(result.amount());
        } catch (BillerInputValidationException exception) {
            throw exception;
        } catch (BillerTimeoutException exception) {
            return InquiryResult.failure(exception.getMessage());
        } catch (BillerGatewayException exception) {
            return InquiryResult.failure(exception.getMessage());
        } catch (RuntimeException exception) {
            return InquiryResult.failure("The biller could not answer this inquiry.");
        }
    }

    private BillerServiceDetails activeService(UUID billerId, UUID serviceId) {
        BillerServiceDetails service = catalog.findActiveService(billerId, serviceId)
                .orElseThrow(() -> new BillerNotFoundException("Unknown biller service"));
        if (!service.active()) {
            throw new BillerNotFoundException("Biller service is not active");
        }
        return service;
    }

    private static Map<String, String> validatedInput(
            BillerServiceDetails service, Map<String, String> submitted, String customerReference) {
        Map<String, String> input = new LinkedHashMap<>();
        if (submitted != null) input.putAll(submitted);
        if (input.isEmpty() && customerReference != null && !customerReference.isBlank()) {
            if (service.inputFields().size() != 1) {
                throw new BillerInputValidationException("Provide values for the biller's required fields.");
            }
            input.put(service.inputFields().getFirst().name(), customerReference.trim());
        }

        Map<String, ServiceInputField> fields = new LinkedHashMap<>();
        service.inputFields().forEach(field -> fields.put(field.name(), field));
        Map<String, String> normalized = new LinkedHashMap<>();
        for (Map.Entry<String, String> submittedField : input.entrySet()) {
            ServiceInputField field = fields.get(submittedField.getKey());
            if (field == null) {
                throw new BillerInputValidationException("An unknown biller input field was supplied.");
            }
            String value = submittedField.getValue();
            if (value == null || value.isBlank()) {
                if (field.required()) throw missing(field);
                continue;
            }
            value = value.trim();
            String regex = field.validationRegex();
            if (regex != null && !regex.isBlank()) {
                try {
                    if (!Pattern.matches(regex, value)) throw invalid(field);
                } catch (PatternSyntaxException exception) {
                    throw new IllegalStateException("Configured biller input validation is invalid");
                }
            }
            normalized.put(submittedField.getKey(), value);
        }
        for (ServiceInputField field : service.inputFields()) {
            if (field.required() && !normalized.containsKey(field.name())) throw missing(field);
        }
        return Map.copyOf(normalized);
    }

    private static void validateAmount(BillerServiceDetails service, BigDecimal amount) {
        if (amount == null || amount.scale() > 2 || amount.compareTo(service.minimumAmount()) < 0
                || amount.compareTo(service.maximumAmount()) > 0) {
            throw new BillerInputValidationException("Amount is outside the configured service range.");
        }
    }

    private static BillerInputValidationException missing(ServiceInputField field) {
        return new BillerInputValidationException("Provide " + field.label() + ".");
    }

    private static BillerInputValidationException invalid(ServiceInputField field) {
        return new BillerInputValidationException("Enter a valid " + field.label() + ".");
    }

    private static BillerPaymentResult paymentResult(BillerGateway.PaymentResult result) {
        return statusResult(result.status(), result.externalReference(), result.failureCode(), result.reason());
    }

    private static BillerPaymentResult statusResult(BillerGateway.PaymentStatus status) {
        return statusResult(status, null, null, null);
    }

    private static BillerPaymentResult statusResult(
            BillerGateway.PaymentStatus status, String externalReference, BillerFailureCode failureCode, String reason) {
        return switch (status) {
            case COMPLETED -> BillerPaymentResult.confirmed(externalReference);
            case FAILED -> BillerPaymentResult.refused(
                    failureCode == null ? BillerFailureCode.BILLER_REFUSED.name() : failureCode.name(),
                    reason == null ? BillerFailureCode.BILLER_REFUSED.customerMessage() : reason);
            case ACCEPTED, UNKNOWN -> new BillerPaymentResult(
                    BillerGatewayPort.BillerPaymentStatus.TIMEOUT,
                    externalReference,
                    reason == null ? "Payment is awaiting biller confirmation." : reason,
                    null);
        };
    }
}
