package com.paylink.biller.integration.aquaco;

import com.paylink.biller.integration.BillerFailureCode;
import com.paylink.biller.integration.BillerGateway;
import com.paylink.biller.integration.BillerGatewayException;
import com.paylink.biller.integration.BillerTimeoutException;
import java.io.StringReader;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamWriter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;

/** XML adapter for the team-approved AquaCo mock contract (FR-15, hard case #3). */
@Component
@EnableConfigurationProperties(AquaCoProperties.class)
public class AquaCoGateway implements BillerGateway {
    private final AquaCoProperties properties;
    private final HttpClient client;

    public AquaCoGateway(AquaCoProperties properties) {
        this.properties = properties;
        this.client = HttpClient.newBuilder().connectTimeout(properties.timeout()).build();
    }

    @Override public String billerCode() { return "AQUACO"; }
    @Override public Duration timeout() { return properties.timeout(); }

    @Override
    public InquiryResult inquire(Map<String, String> customerInput) {
        String account = required(customerInput, "accountNo");
        Element response = post("/soap/inquiry", xml("InquiryRequest", "AccountNo", account));
        requireSuccess(response);
        return new InquiryResult(billerCode(), text(response, "InvoiceRef"),
                amount(response, "DueAmount"), "EGP", "Water bill");
    }

    @Override
    public PaymentResult pay(String paymentReference, BigDecimal amount, Map<String, String> customerInput) {
        String invoiceRef = required(customerInput, "accountNo");
        Element response = post("/soap/payment", xml("PaymentRequest", "InvoiceRef", invoiceRef,
                "PaidAmount", amount.toPlainString(), "PaymentReference", paymentReference));
        String resultCode = text(response, "ResultCode");
        String externalReference = optionalText(response, "TransactionNo");
        if ("00".equals(resultCode)) {
            return new PaymentResult(billerCode(), paymentReference, PaymentStatus.COMPLETED,
                    text(response, "TransactionNo"), null, null);
        }
        if ("12".equals(resultCode)) {
            return new PaymentResult(billerCode(), paymentReference, PaymentStatus.FAILED,
                    externalReference, BillerFailureCode.BILLER_REFUSED,
                    BillerFailureCode.BILLER_REFUSED.customerMessage());
        }
        if ("10".equals(resultCode)) {
            return new PaymentResult(billerCode(), paymentReference, PaymentStatus.FAILED,
                    externalReference, BillerFailureCode.BILLER_REFUSED,
                    BillerFailureCode.BILLER_REFUSED.customerMessage());
        }
        throw new BillerGatewayException(BillerFailureCode.INVALID_BILLER_RESPONSE, null);
    }

    /** AquaCo's agreed proposal has no status-query operation; unresolved calls stay UNKNOWN. */
    @Override public PaymentStatus queryStatus(String paymentReference) { return PaymentStatus.UNKNOWN; }

    private Element post(String path, String body) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(properties.baseUrl() + path))
                    .timeout(timeout())
                    .header("Content-Type", "application/xml; charset=utf-8")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new BillerGatewayException(BillerFailureCode.BILLER_ERROR, null);
            }
            return parse(response.body());
        } catch (java.net.http.HttpTimeoutException ex) {
            throw new BillerTimeoutException(billerCode(), ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new BillerGatewayException(BillerFailureCode.BILLER_ERROR, ex);
        } catch (java.io.IOException ex) {
            throw new BillerGatewayException(BillerFailureCode.BILLER_ERROR, ex);
        }
    }

    private static Element parse(String xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            var builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new org.xml.sax.helpers.DefaultHandler() {
                @Override public void error(org.xml.sax.SAXParseException ex) throws org.xml.sax.SAXException {
                    throw ex;
                }

                @Override public void fatalError(org.xml.sax.SAXParseException ex) throws org.xml.sax.SAXException {
                    throw ex;
                }
            });
            return builder.parse(new InputSource(new StringReader(xml))).getDocumentElement();
        } catch (Exception ex) {
            throw new BillerGatewayException(BillerFailureCode.INVALID_BILLER_RESPONSE, ex);
        }
    }

    private static String xml(String root, String... fields) {
        try {
            StringWriter buffer = new StringWriter();
            XMLStreamWriter writer = XMLOutputFactory.newFactory().createXMLStreamWriter(buffer);
            writer.writeStartDocument("UTF-8", "1.0");
            writer.writeStartElement(root);
            for (int i = 0; i < fields.length; i += 2) {
                writer.writeStartElement(fields[i]);
                writer.writeCharacters(fields[i + 1]);
                writer.writeEndElement();
            }
            writer.writeEndElement();
            writer.writeEndDocument();
            writer.close();
            return buffer.toString();
        } catch (Exception ex) {
            throw new IllegalArgumentException("Could not encode AquaCo XML request", ex);
        }
    }

    private static void requireSuccess(Element response) {
        String code = text(response, "ResultCode");
        if (!"00".equals(code)) {
            throw new BillerGatewayException("10".equals(code)
                    ? BillerFailureCode.BILLER_REFUSED : BillerFailureCode.BILLER_ERROR, null);
        }
    }

    private static BigDecimal amount(Element response, String field) {
        try {
            return new BigDecimal(text(response, field));
        } catch (NumberFormatException ex) {
            throw new BillerGatewayException(BillerFailureCode.INVALID_BILLER_RESPONSE, ex);
        }
    }

    private static String text(Element element, String name) {
        String value = optionalText(element, name);
        if (value == null || value.isBlank()) {
            throw new BillerGatewayException(BillerFailureCode.INVALID_BILLER_RESPONSE, null);
        }
        return value;
    }

    private static String optionalText(Element element, String name) {
        var nodes = element.getElementsByTagName(name);
        return nodes.getLength() == 0 ? null : nodes.item(0).getTextContent().trim();
    }

    private static String required(Map<String, String> input, String field) {
        String value = input.get(field);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Missing required biller input: " + field);
        return value.trim();
    }
}
