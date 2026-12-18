package com.paylink.paylink.biller.catalog;

import java.util.List;

public record CreateBillerCommand(
        String code,
        String name,
        String protocol,
        List<ServiceCommand> services
) {
    public record ServiceCommand(
            String code,
            String name,
            BillerAmountRange amountRange,
            List<InputFieldCommand> inputFields
    ) {}

    public record InputFieldCommand(
            String fieldName,
            String label,
            String dataType,
            boolean required,
            String validationRegex
    ) {}
}