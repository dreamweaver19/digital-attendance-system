package com.attendance;

import com.attendance.service.AccountMail;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MailTest {
    @Autowired MockMvc mvc;
    @MockBean AccountMail mail;
    @Test void codesAreSingleUseAndPurposeBound() throws Exception {
        when(mail.enabled()).thenReturn(true);
        String address = "mail@example.com";
        mvc.perform(post("/api/auth/register").contentType("application/json")
            .content("{\"email\":\"mail@example.com\",\"password\":\"Original123\"}")).andExpect(status().isCreated());
        for (String purpose : new String[]{"verify","reset"}) {
            String prefix = "{\"email\":\"mail@example.com\",\"purpose\":\""+purpose+"\"";
            mvc.perform(post("/api/auth/codes/request").contentType("application/json")
                .content(prefix+"}")).andExpect(status().isOk());
            var code = ArgumentCaptor.forClass(String.class);
            verify(mail).send(eq(address),eq(purpose),code.capture());
            String body=prefix+",\"password\":\"NewPassword123\",\"code\":\""+code.getValue()+"\"}";
            String path="/api/auth/codes/confirm";
            mvc.perform(post(path).contentType("application/json").content(body.replace(purpose,purpose.equals("reset")?"verify":"reset")))
                .andExpect(status().isBadRequest());
            mvc.perform(post(path).contentType("application/json").content(body)).andExpect(status().isOk());
            mvc.perform(post(path).contentType("application/json").content(body)).andExpect(status().isBadRequest());
        }
        mvc.perform(post("/api/auth/login").contentType("application/json")
            .content("{\"email\":\"mail@example.com\",\"password\":\"NewPassword123\"}")).andExpect(status().isOk());
    }
}
