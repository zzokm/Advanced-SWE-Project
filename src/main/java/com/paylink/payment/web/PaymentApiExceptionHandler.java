package com.paylink.payment.web;

import com.paylink.payment.service.BillInquiryFailedException;
import com.paylink.payment.service.BillInquiryRejectedException;
import com.paylink.payment.service.IdempotencyConflictException;
import com.paylink.payment.service.PaymentNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Turns payment errors into clear HTTP answers. */
@RestControllerAdvice
public class PaymentApiExceptionHandler {

    @ExceptionHandler(PaymentNotFoundException.class)
    public ProblemDetail notFound(PaymentNotFoundException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(IdempotencyConflictException.class)
    public ProblemDetail conflict(IdempotencyConflictException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    /** The bill breaks a limit, so there is nothing to pay yet. */
    @ExceptionHandler(BillInquiryRejectedException.class)
    public ProblemDetail unprocessable(BillInquiryRejectedException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
    }

    /** The biller could not answer; showing a made-up bill would be worse than failing. */
    @ExceptionHandler(BillInquiryFailedException.class)
    public ProblemDetail badGateway(BillInquiryFailedException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, e.getMessage());
    }
}
