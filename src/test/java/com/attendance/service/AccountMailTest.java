package com.attendance.service;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;
import static org.hamcrest.Matchers.containsString;

class AccountMailTest {
    @Test
    void brevoUsesTransactionalPayloadAndSuppressesProviderErrors() {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        var mail = new AccountMail("","fake-key","sender@example.com",builder.build());
        assertTrue(mail.enabled());
        server.expect(requestTo("https://api.brevo.com/v3/smtp/email"))
                .andExpect(header("api-key","fake-key"))
                .andExpect(jsonPath("$.sender.email").value("sender@example.com"))
                .andExpect(jsonPath("$.to[0].email").value("learner@example.com"))
                .andExpect(jsonPath("$.textContent").value(containsString("123abc")))
                .andRespond(withStatus(HttpStatus.CREATED));
        server.expect(requestTo("https://api.brevo.com/v3/smtp/email"))
                .andExpect(jsonPath("$.subject").value("AttendIQ password reset"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED).body("private provider information"));
        mail.send("learner@example.com","verify","123abc");
        assertThrows(AccountMail.DeliveryUnavailable.class,
                () -> mail.send("learner@example.com","reset","123abc"));
        server.verify();
    }

    @Test
    void disabledUntilConfiguredAndResendStillSupported() {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        var http = builder.build();
        assertFalse(new AccountMail(""," ","sender@example.com",http).enabled());
        assertFalse(new AccountMail("","fake","",http).enabled());
        assertFalse(new AccountMail("","fake","invalid",http).enabled());
        server.expect(requestTo("https://api.resend.com/emails"))
                .andExpect(header("Authorization","Bearer mock"))
                .andRespond(withSuccess());
        new AccountMail("mock","","sender@example.com",http).send("learner@example.com","verify","abc");
        server.verify();
    }
}
