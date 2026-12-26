package com.attendance;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"INITIAL_ADMIN_EMAIL=owner@example.com",
        "INITIAL_ADMIN_PASSWORD=test-only-initial-password", "spring.datasource.url=jdbc:h2:mem:access"})
@AutoConfigureMockMvc
@Transactional
class AttendanceAccessTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    JsonNode call(String method, String path, String token, String body, int expected) throws Exception {
        var req = request(HttpMethod.valueOf(method), "/api/" + path).contentType(MediaType.APPLICATION_JSON);
        if (token != null) req.header("Authorization", "Bearer " + token);
        if (body != null) req.content(body);
        var result = mvc.perform(req).andExpect(status().is(expected)).andReturn();
        return json.readTree(result.getResponse().getContentAsString());
    }

    @Test
    void attendanceRequiresStaffAndExplicitLink() throws Exception {
        String owner = call("POST", "auth/login", null, """
                {"email":"owner@example.com","password":"test-only-initial-password"}
                """, 200).get("token").asText();
        String student = call("POST", "auth/register", null, """
                {"email":"demo@example.com","password":"TestOnly123"}
                """, 201).get("token").asText();
        assertEquals("Invalid email or password", call("POST", "auth/login", null, """
                {"email":"demo@example.com","password":"NotCorrect123"}
                """, 401).path("message").asText());
        long id = call("POST", "students", owner, """
                {"email":"demo@example.com","name":"Demo Student"}
                """, 201).path("id").asLong();
        long course = call("POST", "courses", owner, """
                {"code":"DEMO1","name":"Demo Course","active":true,"credits":2}
                """, 201).path("id").asLong();
        String mark = """
                {"studentId":%d,"courseId":%d,"date":"2026-10-08","status":"PRESENT"}
                """.formatted(id, course);
        call("POST", "attendance/mark", student, mark, 403);
        call("GET", "attendance/all", student, null, 403);
        call("GET", "students", student, null, 403);
        call("GET", "admin/dashboard", student, null, 403);
        call("POST", "attendance/mark", owner, mark, 201);
        call("POST", "attendance/mark", owner, mark, 400);
        assertTrue(call("GET", "attendance/mine", student, null, 200).isEmpty());
        String link = "students/" + id + "/account?linked=";
        call("PUT", link + "true", student, null, 403);
        call("PUT", link + "true", owner, null, 200);
        assertEquals("PRESENT", call("GET", "attendance/mine", student, null, 200).get(0).get("status").asText());
        assertEquals(100.0, call("GET", "attendance/mine/summary", student, null, 200)
                .get(0).get("attendancePercentage").asDouble());
        call("PUT", link + "false", owner, null, 200);
        assertTrue(call("GET", "attendance/mine", student, null, 200).isEmpty());
    }

    @Test
    void onlyConfiguredBrowserOriginsPassPreflight() throws Exception {
        for (String origin : new String[]{"http://localhost:5173", "https://unlisted.example"}) {
            var result = mvc.perform(request(HttpMethod.OPTIONS, "/api/auth/login")
                    .header("Origin", origin).header("Access-Control-Request-Method", "POST")
                    .header("Access-Control-Request-Headers", "content-type"));
            if (origin.equals("http://localhost:5173")) {
                result.andExpect(status().isOk());
                assertEquals(origin, result.andReturn().getResponse().getHeader("Access-Control-Allow-Origin"));
            } else {
                result.andExpect(status().isForbidden());
            }
        }
    }

    @Test
    @org.springframework.security.test.context.support.WithMockUser(username="owner@example.com", roles="ADMIN")
    void protectsHistoryAndRejectsConflictingEdits() throws Exception {
        long student = call("POST", "students", null, """
                {"email":"history@example.com","name":"History Student"}
                """, 201).get("id").asLong();
        long course = call("POST", "courses", null, """
                {"code":"LAB1","name":"Demo Lab","active":true}
                """, 201).get("id").asLong();
        String body = """
                {"studentId":%d,"courseId":%d,"date":"2026-10-08","status":"PRESENT"}
                """.formatted(student, course);
        call("POST", "attendance/mark", null, body.replace("PRESENT","UNKNOWN"), 400);
        call("POST", "attendance/mark", null, body.replace("courseId\":" + course, "courseId\":999999"), 404);
        long mark = call("POST", "attendance/mark", null, body, 201).get("id").asLong();
        String next = body.replace("10-08", "10-09");
        call("POST", "attendance/mark", null, next, 201);
        call("PUT", "attendance/" + mark, null, next, 400);
        call("PUT", "attendance/" + mark, null, body.replace("courseId\":" + course, "courseId\":999999"), 400);
        call("PUT", "attendance/" + mark, null, body.replace("PRESENT", "LATE"), 200);
        assertEquals(50, call("GET", "attendance/summary/student/" + student, null, null, 200)
                .get("attendancePercentage").asInt());
        call("DELETE", "students/" + student, null, null, 400);
        call("DELETE", "courses/" + course, null, null, 400);
    }
}
