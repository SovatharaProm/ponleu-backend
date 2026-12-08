package com.ponleu.security;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import org.springframework.stereotype.Component;

@Component
@Converter
public class EncryptedStringConverter implements AttributeConverter<String, byte[]> {

    private final PersonalDataProtector protector;

    public EncryptedStringConverter(PersonalDataProtector protector) {
        this.protector = protector;
    }

    @Override
    public byte[] convertToDatabaseColumn(String value) {
        return protector.encryptText(value);
    }

    @Override
    public String convertToEntityAttribute(byte[] stored) {
        return protector.decryptText(stored);
    }
}
