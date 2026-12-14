package com.paylink.payment.persistence;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Map;

/** Stores biller input as JSON text without logging or exposing the submitted values. */
@Converter
public class CustomerInputConverter implements AttributeConverter<Map<String, String>, String> {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<Map<String, String>> INPUT_TYPE = new TypeReference<>() {};

    @Override
    public String convertToDatabaseColumn(Map<String, String> customerInput) {
        try {
            return MAPPER.writeValueAsString(customerInput == null ? Map.of() : customerInput);
        } catch (java.io.IOException exception) {
            throw new IllegalArgumentException("Could not store biller input", exception);
        }
    }

    @Override
    public Map<String, String> convertToEntityAttribute(String storedInput) {
        if (storedInput == null || storedInput.isBlank()) return Map.of();
        try {
            return Map.copyOf(MAPPER.readValue(storedInput, INPUT_TYPE));
        } catch (java.io.IOException exception) {
            throw new IllegalArgumentException("Stored biller input is malformed", exception);
        }
    }
}
