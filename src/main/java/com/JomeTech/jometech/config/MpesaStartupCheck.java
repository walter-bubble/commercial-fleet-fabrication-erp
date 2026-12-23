package com.JomeTech.jometech.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

/**
 * Logs a clear warning at startup when M-Pesa B2C (salary / supplier payouts) cannot work,
 * instead of failing later on the first payout. It never stops the application from starting.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MpesaStartupCheck implements ApplicationRunner {

    private final ResourceLoader resourceLoader;

    @Value("${payment-kit.mpesa.enabled:false}")
    private boolean mpesaEnabled;

    @Value("${payment-kit.mpesa.security-credential:}")
    private String securityCredential;

    @Value("${payment-kit.mpesa.certificate-path:}")
    private String certificatePath;

    @Value("${payment-kit.mpesa.initiator-name:}")
    private String initiatorName;

    @Value("${payment-kit.mpesa.initiator-password:}")
    private String initiatorPassword;

    @Override
    public void run(ApplicationArguments args) {
        if (!mpesaEnabled) {
            return;
        }
        boolean hasPreEncryptedCred = securityCredential != null && !securityCredential.isBlank();

        if (!hasPreEncryptedCred) {
            if (certificatePath == null || certificatePath.isBlank()) {
                log.warn("M-Pesa B2C: neither MPESA_SECURITY_CREDENTIAL nor MPESA_CERT_PATH is configured (payouts will fail).");
            } else if (!resourceLoader.getResource(certificatePath).exists()) {
                log.warn("M-Pesa B2C: certificate not found at '{}' and MPESA_SECURITY_CREDENTIAL is not set. Salary and supplier payouts will fail until configured.", certificatePath);
            }
        }

        if (initiatorName == null || initiatorName.isBlank()
                || (!hasPreEncryptedCred && (initiatorPassword == null || initiatorPassword.isBlank()))) {
            log.warn("M-Pesa B2C: initiator credentials are incomplete (set MPESA_INITIATOR_NAME and MPESA_SECURITY_CREDENTIAL or MPESA_INITIATOR_PASSWORD).");
        }
    }
}
