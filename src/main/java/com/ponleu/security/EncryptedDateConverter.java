package com.ponleu.security;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.time.LocalDate;
import org.springframework.stereotype.Component;

@Component
@Converter
public class EncryptedDateConverter implements AttributeConverter<LocalDate, byte[]> {

    private final PersonalDataProtector protector;

    public EncryptedDateConverter(PersonalDataProtector protector) {
        this.protector = protector;
    }

    @Override
    public byte[] convertToDatabaseColumn(LocalDate value) {
        return value == null ? null : protector.encryptText(value.toString());
    }

    @Override
    public LocalDate convertToEntityAttribute(byte[] stored) {
        return stored == null ? null : LocalDate.parse(protector.decryptText(stored));
    }
}
