package com.JomeTech.jometech.util;

import com.PaymentKit.config.mpesa.MpesaFailureClassifier;

public final class PayoutFailureClassifier {
    private PayoutFailureClassifier() {}

    public static boolean mayHaveBeenSent(Throwable failure) {
        return MpesaFailureClassifier.mayHaveBeenAccepted(failure);
    }
}
