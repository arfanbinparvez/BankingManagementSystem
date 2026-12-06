package com.app.bankingapi.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

@Component
public class TwilioSmsSender {
    private final RestClient restClient;
    private final String accountSid;
    private final String authToken;
    private final String fromNumber;

    public TwilioSmsSender(@Value("${mfa.sms.twilio.account-sid:}") String accountSid,
            @Value("${mfa.sms.twilio.auth-token:}") String authToken,
            @Value("${mfa.sms.twilio.from-number:}") String fromNumber) {
        this.restClient = RestClient.builder().baseUrl("https://api.twilio.com").build();
        this.accountSid = accountSid;
        this.authToken = authToken;
        this.fromNumber = fromNumber;
    }

    public void send(String to, String code, boolean enabled) {
        if (!enabled || accountSid.isBlank() || authToken.isBlank() || fromNumber.isBlank()) {
            throw new com.app.bankingapi.exception.SmsNotConfiguredException();
        }
        LinkedMultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("To", to);
        form.add("From", fromNumber);
        form.add("Body", "Your Small Banking verification code is " + code + ". It expires in 5 minutes.");
        restClient.post()
                .uri("/2010-04-01/Accounts/{sid}/Messages.json", accountSid)
                .headers(headers -> headers.setBasicAuth(accountSid, authToken))
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .toBodilessEntity();
    }
}
