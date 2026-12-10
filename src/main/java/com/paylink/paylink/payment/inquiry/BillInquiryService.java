package com.paylink.paylink.payment.inquiry;

/** Inquires about a bill without moving any money (FR-8). */
public interface BillInquiryService {

    BillInquiryView inquire(BillInquiryRequest request);
}
