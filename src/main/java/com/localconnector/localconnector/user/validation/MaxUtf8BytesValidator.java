
package com.localconnector.localconnector.user.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.nio.charset.StandardCharsets;

public class MaxUtf8BytesValidator
        implements ConstraintValidator<MaxUtf8Bytes, String> {

    private int maxBytes;

    @Override
    public void initialize(MaxUtf8Bytes annotation) {
        this.maxBytes = annotation.value();
    }

    @Override
    public boolean isValid(
            String value,
            ConstraintValidatorContext context) {

        // Let @NotBlank handle null and empty values.
        if (value == null) {
            return true;
        }

        int byteLength = value.getBytes(StandardCharsets.UTF_8).length;

        return byteLength <= maxBytes;
    }
}
