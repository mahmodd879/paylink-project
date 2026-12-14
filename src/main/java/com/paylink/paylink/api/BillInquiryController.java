package com.paylink.paylink.api;

import com.paylink.paylink.payment.inquiry.BillInquiryRequest;
import com.paylink.paylink.payment.inquiry.BillInquiryService;
import com.paylink.paylink.payment.inquiry.BillInquiryView;
import com.paylink.paylink.payment.port.BillerKey;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Bill inquiry")
public class BillInquiryController {

    private final BillInquiryService inquiryService;

    public BillInquiryController(BillInquiryService inquiryService) {
        this.inquiryService = inquiryService;
    }

    @PostMapping("/bill-inquiries")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Inquire about a bill and show the total (FR-8)",
            description = "No money moves at this step.")
    public BillInquiryView inquire(
            @Valid @RequestBody CreateBillInquiryRequest request
    ) {
        return inquiryService.inquire(new BillInquiryRequest(
                request.customerId(),
                new BillerKey(
                        request.billerCode(),
                        request.serviceCode()
                ),
                request.inputFields()
        ));
    }
}
