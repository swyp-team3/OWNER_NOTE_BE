package com.ownernote.estimate.controller.dto;

import com.ownernote.estimate.domain.DepositType;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class DepositAmountValidator implements ConstraintValidator<ValidDepositAmount, DepositTerms> {

    @Override
    public boolean isValid(DepositTerms terms, ConstraintValidatorContext context) {
        if (terms == null || terms.depositType() != DepositType.CUSTOM || terms.depositAmount() != null) {
            return true;
        }

        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                .addPropertyNode("depositAmount")
                .addConstraintViolation();
        return false;
    }
}
