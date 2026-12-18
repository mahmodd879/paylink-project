package com.paylink.paylink.reconciliation;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class SettlementCsvParser {

    public List<SettlementRecord> parse(
            Reader reader,
            String billerCode
    ) {
        Objects.requireNonNull(reader, "reader");

        if (billerCode == null || billerCode.isBlank()) {
            throw new IllegalArgumentException(
                    "Biller code cannot be blank"
            );
        }

        List<SettlementRecord> records = new ArrayList<>();

        try {
            BufferedReader input = new BufferedReader(reader);
            String headerLine = input.readLine();

            if (headerLine == null) {
                throw parsingError(1, "Settlement file is empty");
            }

            if (headerLine.startsWith("\uFEFF")) {
                headerLine = headerLine.substring(1);
            }

            List<String> headers = parseCsvRow(headerLine, 1).stream()
                    .map(String::trim)
                    .toList();

            if (headers.size() != 2) {
                throw parsingError(
                        1,
                        "Expected payment_reference and bill_amount columns"
                );
            }

            int referenceIndex = headers.indexOf("payment_reference");
            int amountIndex = headers.indexOf("bill_amount");

            if (referenceIndex < 0
                    || amountIndex < 0
                    || referenceIndex == amountIndex) {
                throw parsingError(
                        1,
                        "Expected payment_reference and bill_amount columns"
                );
            }

            String line;
            int lineNumber = 1;

            while ((line = input.readLine()) != null) {
                lineNumber++;

                if (line.isBlank()) {
                    continue;
                }

                List<String> fields = parseCsvRow(line, lineNumber);

                if (fields.size() != headers.size()) {
                    throw parsingError(
                            lineNumber,
                            "Expected " + headers.size() + " columns"
                    );
                }

                String paymentReference =
                        fields.get(referenceIndex).trim();

                if (paymentReference.isBlank()) {
                    throw parsingError(
                            lineNumber,
                            "payment_reference cannot be blank"
                    );
                }

                String amountValue = fields.get(amountIndex).trim();
                BigDecimal billAmount;

                try {
                    billAmount = new BigDecimal(amountValue);
                } catch (NumberFormatException exception) {
                    throw parsingError(
                            lineNumber,
                            "Invalid bill_amount: " + amountValue
                    );
                }

                records.add(new SettlementRecord(
                        paymentReference,
                        billerCode,
                        billAmount
                ));
            }
        } catch (IOException exception) {
            throw new SettlementFileParsingException(
                    "Could not read settlement file: "
                            + exception.getMessage(),
                    exception
            );
        }

        return List.copyOf(records);
    }

    private static List<String> parseCsvRow(String row, int lineNumber) {
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean insideQuotes = false;
        boolean quoteClosed = false;

        for (int index = 0; index < row.length(); index++) {
            char character = row.charAt(index);

            if (insideQuotes) {
                if (character == '"') {
                    if (index + 1 < row.length()
                            && row.charAt(index + 1) == '"') {
                        field.append('"');
                        index++;
                    } else {
                        insideQuotes = false;
                        quoteClosed = true;
                    }
                } else {
                    field.append(character);
                }
            } else if (character == ',') {
                fields.add(field.toString());
                field.setLength(0);
                quoteClosed = false;
            } else if (character == '"') {
                if (field.length() != 0 || quoteClosed) {
                    throw parsingError(
                            lineNumber,
                            "Unexpected quote in CSV row"
                    );
                }
                insideQuotes = true;
            } else {
                if (quoteClosed) {
                    throw parsingError(
                            lineNumber,
                            "Unexpected character after closing quote"
                    );
                }
                field.append(character);
            }
        }

        if (insideQuotes) {
            throw parsingError(lineNumber, "Unclosed quoted field");
        }

        fields.add(field.toString());
        return fields;
    }

    private static SettlementFileParsingException parsingError(
            int lineNumber,
            String message
    ) {
        return new SettlementFileParsingException(
                "Invalid settlement file at line "
                        + lineNumber + ": " + message
        );
    }

    public static class SettlementFileParsingException
            extends RuntimeException {

        public SettlementFileParsingException(String message) {
            super(message);
        }

        public SettlementFileParsingException(
                String message,
                Throwable cause
        ) {
            super(message, cause);
        }
    }
}