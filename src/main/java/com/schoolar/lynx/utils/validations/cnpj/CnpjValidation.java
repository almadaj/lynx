package com.schoolar.lynx.utils.validations.cnpj;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class CnpjValidation
        implements ConstraintValidator<ValidCnpj, String> {

    @Override
    public boolean isValid(String cnpj, ConstraintValidatorContext context) {

        if (cnpj == null || cnpj.isBlank()) {
            return true;
        }

        cnpj = cnpj.replaceAll("\\D", "");

        if (cnpj.length() != 14) {
            return false;
        }

        if (cnpj.chars().distinct().count() == 1) {
            return false;
        }

        return validateDigits(cnpj);
    }

    private boolean validateDigits(String cnpj) {
        int firstDigit = calculateDigit(cnpj.substring(0, 12));
        int secondDigit = calculateDigit(cnpj.substring(0, 12) + firstDigit);

        return cnpj.charAt(12) - '0' == firstDigit
                && cnpj.charAt(13) - '0' == secondDigit;
    }

    private int calculateDigit(String value) {
        int[] weights = value.length() == 12
                ? new int[]{5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2}
                : new int[]{6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};

        int sum = 0;

        for (int i = 0; i < value.length(); i++) {
            sum += (value.charAt(i) - '0') * weights[i];
        }

        int remainder = sum % 11;

        return remainder < 2 ? 0 : 11 - remainder;
    }
}
