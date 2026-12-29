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
        assertEquals(0, call("GET", "reports/attendance", student, null, 200).get("total").asInt());
        call("PUT", link + "true", owner, null, 200);
        em.flush();
        assertEquals(1, call("GET", "reports/attendance", student, null, 200).get("total").asInt());
        assertEquals(1, call("GET", "reports/summary", student, null, 200).get("total").asInt());
        assertEquals("PRESENT", call("GET", "attendance/mine", student, null, 200).get(0).get("status").asText());
        assertEquals(100.0, call("GET", "attendance/mine/summary", student, null, 200)
                .get(0).get("attendancePercentage").asDouble());
        call("PUT", link + "false", owner, null, 200);
        assertTrue(call("GET", "attendance/mine", student, null, 200).isEmpty());
    }

    @Test
    void studentCatalogueRequiresBothAccountLinkAndCurrentEnrollment() throws Exception {
        String admin = call("POST", "auth/login", null, """
                {"email":"owner@example.com","password":"test-only-initial-password"}
                """, 200).path("token").asText();
        String student = call("POST", "auth/register", null, """
                {"email":"catalogue@example.com","password":"TestOnly123"}
                """, 201).path("token").asText();
        long id = call("POST", "students", admin, """
                {"name":"Catalogue Student","email":"catalogue@example.com"}
                """, 201).path("id").asLong();
        long mine = call("POST", "courses", admin, """
                {"code":"ART","name":"Art","active":true}
                """, 201).path("id").asLong();
        long other = call("POST", "courses", admin, """
                {"code":"BIO","name":"Biology","active":true}
                """, 201).path("id").asLong();
        String link = "students/" + id + "/account?linked=";
        String enrollment = "admin/courses/" + mine + "/enrollments/" + id;
        call("PUT", enrollment, admin, null, 204);
        em.flush();
        assertEquals(0, call("GET", "courses/page", student, null, 200).get("total").asInt());
        call("GET", "courses/" + mine, student, null, 403);
        call("PUT", link + "true", admin, null, 200);
        em.flush();
        assertEquals(2, call("GET", "courses/page", admin, null, 200).get("total").asInt());
        for (String path : new String[]{"courses", "courses/active"}) {
            var rows = call("GET", path, student, null, 200);
            assertEquals(1, rows.size());
            assertEquals(mine, rows.get(0).get("id").asLong());
        }
        var page = call("GET", "courses/page?size=1", student, null, 200);
        assertEquals(1, page.get("total").asInt());
        assertEquals(mine, page.at("/items/0/id").asLong());
        assertEquals(0, call("GET", "courses/page?q=biology", student, null, 200).get("total").asInt());
        call("GET", "courses/" + mine, student, null, 200);
        call("GET", "courses/" + other, student, null, 403);
        call("DELETE", enrollment, admin, null, 204);
        em.flush();
        assertTrue(call("GET", "courses", student, null, 200).isEmpty());
        call("GET", "courses/" + mine, student, null, 403);
        call("PUT", enrollment, admin, null, 204);
        call("PUT", link + "false", admin, null, 200);
        em.flush();
        assertTrue(call("GET", "courses/active", student, null, 200).isEmpty());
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

    @Autowired jakarta.persistence.EntityManager em;

    @Test
    void facultyScopeAppliesToWritesPagesAggregatesAndLegacyRoutes() throws Exception {
        String admin = call("POST", "auth/login", null, """
                {"email":"owner@example.com","password":"test-only-initial-password"}
                """, 200).get("token").asText();
        String credentials = """
                {"name":"Demo Faculty","email":"faculty@example.com","password":"TestOnly123"}
                """;
        var signup = call("POST", "auth/register", null, credentials, 201);
        String oldToken = signup.path("token").asText();
        long id = call("POST", "students", admin, """
                {"email":"learner@example.com","name":"Learner"}
                """, 201).get("id").asLong();
        long first = call("POST", "courses", admin, """
                {"code":"BIO","name":"Biology","active":true}
                """, 201).get("id").asLong();
        long second = call("POST", "courses", admin, """
                {"code":"MATH","name":"Mathematics","active":true}
                """, 201).get("id").asLong();
        String endpoint = "admin/courses/" + first + "/faculty";
        String assignment = """
                {"email":"faculty@example.com","promote":true}
                """;
        call("PUT", endpoint, oldToken, assignment, 403);
        call("PUT", endpoint, admin, assignment.replace("true","false"), 400);
        call("PUT", endpoint, admin, assignment, 204);
        em.flush();
        call("GET", "courses", oldToken, null, 401);
        String teacher = call("POST", "auth/login", null, credentials, 200).get("token").asText();
        assertEquals(1, call("GET", endpoint, admin, null, 200).size());
        assertEquals(1, call("GET", "courses/page", teacher, null, 200).get("total").asInt());
        String roster = "admin/courses/" + first + "/enrollments/" + id;
        assertEquals(0, call("GET", "students", teacher, null, 200).size());
        call("PUT", roster, teacher, null, 403);
        call("PUT", roster, admin, null, 204);
        call("PUT", roster, admin, null, 204);
        em.flush();
        assertEquals(1, call("GET", "reports/overview", teacher, null, 200).path("totalStudents").asInt());
        assertEquals(0, call("GET", "attendance/summary", teacher, null, 200).at("/0/totalClasses").asInt());
        assertEquals(1, call("GET", "students/page?q=learner", teacher, null, 200).get("total").asInt());
        call("GET", "courses/" + second, teacher, null, 403);
        String format = """
                {"studentId":%d,"courseId":%d,"date":"2026-06-0%d","status":"%s"}
                """;
        String other = format.formatted(id, second, 1, "ABSENT");
        long mark = call("POST", "attendance/mark", admin, other, 201).get("id").asLong();
        call("POST", "attendance/mark", teacher, other, 403);
        call("PUT", "attendance/" + mark, teacher, other, 403);
        for (int day = 1; day <= 3; day++) {
            call("POST", "attendance/mark", teacher, format.formatted(id, first, day, "PRESENT"), 201);
        }
        em.flush();
        var page = call("GET", "reports/attendance?size=2&page=1", teacher, null, 200);
        assertEquals(3, page.get("total").asInt());
        assertEquals(1, page.get("items").size());
        assertEquals("2026-06-01", page.at("/items/0/date").asText());
        assertEquals(0, call("GET", "reports/attendance?status=ABSENT", teacher, null, 200).path("total").asInt());
        assertEquals(1, call("GET", "reports/attendance?date=2026-06-02", teacher, null, 200).path("total").asInt());
        assertEquals(4, call("GET", "reports/attendance", admin, null, 200).path("total").asInt());
        assertEquals(0, call("GET", "reports/attendance?page=8", teacher, null, 200).get("items").size());
        call("GET", "reports/attendance?size=101", teacher, null, 400);
        call("GET", "reports/summary?page=-1", teacher, null, 400);
        assertEquals(100, call("GET", "reports/overview?today=2026-06-01", teacher, null, 200)
                .get("overallAttendanceRate").asInt());
        assertEquals(75, call("GET", "reports/overview", admin, null, 200).get("overallAttendanceRate").asInt());
        assertEquals(3, call("GET", "reports/summary", teacher, null, 200).at("/items/0/totalClasses").asInt());
        assertEquals(3, call("GET", "attendance/summary", teacher, null, 200).at("/0/totalClasses").asInt());
        assertEquals(3, call("GET", "attendance/all", teacher, null, 200).size());
        assertEquals(1, call("GET", "attendance/date/2026-06-01", teacher, null, 200).size());
        call("GET", "attendance/course/" + second, teacher, null, 403);
        // Both courses assigned, but only the first has this student.
        call("PUT", "admin/courses/" + second + "/faculty", admin, assignment, 204);
        em.flush();
        assertEquals(0, call("GET", "students/page?courseId=" + second, teacher, null, 200).path("total").asInt());
        call("POST", "attendance/mark", teacher, format.formatted(id, second, 4, "LATE"), 403);
        call("PUT", "attendance/" + mark, teacher, other, 403);
        assertEquals(3, call("GET", "reports/attendance", teacher, null, 200).path("total").asInt());
        assertEquals(3, call("GET", "attendance/all", teacher, null, 200).size());
        call("DELETE", roster, teacher, null, 403);
        call("DELETE", roster, admin, null, 204);
        em.flush();
        assertEquals(0, call("GET", "students/search?q=learner", teacher, null, 200).size());
        assertEquals(0, call("GET", "students/all", teacher, null, 200).size());
        call("GET", "students/" + id, teacher, null, 404);
        call("GET", "attendance/student/" + id, teacher, null, 404);
        assertEquals(0, call("GET", "attendance/summary", teacher, null, 200).size());
        assertEquals(0, call("GET", "reports/summary", teacher, null, 200).path("total").asInt());
        assertEquals(0, call("GET", "reports/overview", teacher, null, 200).path("totalStudents").asInt());
        assertEquals(0, call("GET", "attendance/all", teacher, null, 200).size());
        assertEquals(4, call("GET", "reports/attendance", admin, null, 200).path("total").asInt());
        call("DELETE", "admin/courses/" + second + "/faculty/" + signup.get("id").asLong(), admin, null, 204);
        call("DELETE", endpoint + "/" + signup.get("id").asLong(), admin, null, 204);
        em.flush();
        assertEquals(0, call("GET", "reports/attendance", teacher, null, 200).get("total").asInt());
        call("GET", "students/page", teacher, null, 403);
        call("GET", "students", teacher, null, 403);
        assertEquals(0, call("GET", "courses", teacher, null, 200).size());
        call("POST", "attendance/mark", teacher, format.formatted(id, first, 4, "LATE"), 403);
    }

    @Test
    void directoryAndReportsUseCurrentEnrollmentEvenAfterReassignment() throws Exception {
        String admin = call("POST", "auth/login", null, """
                {"email":"owner@example.com","password":"test-only-initial-password"}
                """, 200).path("token").asText();
        String credentials = """
                {"name":"Instructor","email":"staff@example.com","password":"TestOnly123"}
                """;
        call("POST", "auth/register", null, credentials, 201);
        long a = call("POST", "courses", admin, """
                {"code":"SCI","name":"Science","active":true}
                """, 201).path("id").asLong();
        long b = call("POST", "courses", admin, """
                {"code":"ART","name":"Arts","active":true}
                """, 201).path("id").asLong();
        long first = call("POST", "students", admin, """
                {"name":"Alice","email":"alice@example.com"}
                """, 201).path("id").asLong();
        long second = call("POST", "students", admin, """
                {"name":"Ben","email":"ben@example.com"}
                """, 201).path("id").asLong();
        String science = "admin/courses/" + a;
        String arts = "admin/courses/" + b;
        String assignment = """
                {"email":"staff@example.com","promote":true}
                """;
        call("PUT", science + "/faculty", admin, assignment, 204);
        call("PUT", science + "/enrollments/" + first, admin, null, 204);
        call("PUT", arts + "/enrollments/" + second, admin, null, 204);
        em.flush();
        String teacher = call("POST", "auth/login", null, credentials, 200).path("token").asText();
        call("GET", "students/page?courseId=" + b, teacher, null, 403);
        call("GET", "students/" + second, teacher, null, 404);
        call("GET", "students/" + first, teacher, null, 200);
        assertEquals(0, call("GET", "students/page?q=ben", teacher, null, 200).path("total").asInt());
        assertEquals(1, call("GET", "students/page?size=1", teacher, null, 200).path("total").asInt());
        assertEquals(2, call("GET", "students", admin, null, 200).size());
        String data = """
                {"studentId":%d,"courseId":%d,"date":"2026-05-18","status":"PRESENT"}
                """.formatted(first, a);
        long mark = call("POST", "attendance/mark", teacher, data, 201).path("id").asLong();
        call("PUT", arts + "/faculty", admin, assignment, 204);
        call("PUT", arts + "/enrollments/" + first, admin, null, 204);
        em.flush();
        assertEquals(2, call("GET", "students", teacher, null, 200).size());
        assertEquals(2, call("GET", "reports/summary", teacher, null, 200).path("total").asInt());
        assertEquals(1, call("GET", "attendance/summary", teacher, null, 200).at("/0/totalClasses").asInt());
        call("DELETE", science + "/enrollments/" + first, admin, null, 204);
        em.flush();
        call("GET", "students/" + first, teacher, null, 200);
        call("PUT", "attendance/" + mark, teacher, data, 403);
        assertEquals(0, call("GET", "reports/attendance", teacher, null, 200).path("total").asInt());
        assertEquals(0, call("GET", "reports/overview?today=2026-05-18", teacher, null, 200).path("presentToday").asInt());
        assertEquals(0, call("GET", "attendance/student/" + first, teacher, null, 200).size());
        call("PUT", science + "/enrollments/" + first, admin, null, 204);
        em.flush();
        assertEquals(1, call("GET", "reports/attendance", teacher, null, 200).path("total").asInt());
        call("PUT", "attendance/" + mark, teacher, data.replace("PRESENT", "LATE"), 200);
    }

    @Test
    void sessionsAuditBulkAndDates() throws Exception {
        var auth = call("POST","auth/login",null,"""
                {"email":"owner@example.com","password":"test-only-initial-password"}
                """,200);
        String token = auth.get("token").asText();
        call("PATCH","admin/users/"+auth.get("id").asLong()+"/toggle",token,null,400);
        long course = call("POST","courses",token,"""
                {"name":"Session Lab","code":"LAB9","active":true}
                """,201).get("id").asLong();
        long id = call("POST","students",token,"""
                {"name":"Batch Student","email":"batch@example.com"}
                """,201).get("id").asLong();
        String batch = """
                {"courseId":%d,"date":"2025-01-02","period":2,"marks":[{"studentId":%d,"status":"PRESENT"}]}
                """.formatted(course,id);
        call("PUT","admin/courses/"+course+"/enrollments/"+id,token,null,204);
        em.flush();
        call("POST","attendance/bulk",token,batch.replace("2025","2999"),400);
        call("POST","attendance/bulk",token,batch,201);
        call("POST","attendance/bulk",token,batch,400);
        String single = """
                {"courseId":%d,"studentId":%d,"date":"2025-01-02","period":1,"status":"LATE"}
                """.formatted(course,id);
        call("POST","attendance/mark",token,single.replace("2025","2999"),400);
        long mark = call("POST","attendance/mark",token,single,201).get("id").asLong();
        call("PUT","attendance/"+mark,token,single.replace("2025","2999"),400);
        call("PUT","attendance/"+mark,token,single.replace("LATE","EXCUSED"),200);
        em.flush();
        var audit = call("GET","attendance/"+mark+"/audit",token,null,200);
        assertEquals(2,audit.size());
        assertEquals("LATE",audit.at("/0/beforeStatus").asText());
        assertEquals("EXCUSED",audit.at("/0/afterStatus").asText());
        assertEquals(2,call("GET","reports/trends",token,null,200).at("/0/total").asInt());
        var csv = mvc.perform(request(HttpMethod.GET,"/api/reports/export?status=PRESENT")
                .header("Authorization","Bearer "+token)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertTrue(csv.contains("Batch Student") && !csv.contains("EXCUSED"));
    }

    @Test
    void passwordChangeInvalidatesExistingSessions() throws Exception {
        String credentials = """
            {"email":"revoke@example.com","password":"Original123"}
            """;
        String old = call("POST","auth/register",null,credentials,201).path("token").asText();
        call("PUT","auth/change-password",old,"""
            {"currentPassword":"Original123","newPassword":"Replacement123"}
            """,200);
        em.flush();
        call("GET","auth/me",old,null,401);
        call("POST","auth/login",null,credentials,401);
        call("POST","auth/login",null,credentials.replace("Original","Replacement"),200);
    }

    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Test
    void largeStudentExportSpansFetchWindowsWithoutLeakingAnotherStudent() throws Exception {
        var account = call("POST","auth/register",null,
            """
            {"email":"volume@example.com","password":"TestOnlyPass123!","name":"CSV Learner"}
            """,201);
        jdbc.update("insert into students(name,email,linked_user_id) values ('CSV Learner','volume@example.com',?)",
                account.path("id").asLong());
        jdbc.update("insert into students(name,email) values ('Outside','other-export@example.com')");
        jdbc.update("insert into courses(name,code,active) values ('History','CSV1200',true)");
        long course = jdbc.queryForObject("select id from courses where code='CSV1200'",Long.class);
        long learner = jdbc.queryForObject("select id from students where email='volume@example.com'",Long.class);
        long other = jdbc.queryForObject("select id from students where email='other-export@example.com'",Long.class);
        var sessions = new java.util.ArrayList<Object[]>();
        var marks = new java.util.ArrayList<Object[]>();
        for (int i=0; i<1200; i++) {
            var date = java.time.LocalDate.of(2025,12,31).minusDays(i/12);
            int period = i%12+1;
            sessions.add(new Object[]{course,date,period});
            marks.add(new Object[]{learner,course,date,period,i%4==0?"ABSENT":"PRESENT","row-"+i});
        }
        marks.add(new Object[]{other,course,sessions.get(0)[1],1,"ABSENT","private"});
        jdbc.batchUpdate("insert into class_sessions(course_id,class_date,period_no) values (?,?,?)",sessions);
        jdbc.batchUpdate("insert into attendance(student_id,course_id,date,period_no,status,remarks) values (?,?,?,?,?,?)",marks);
        for (String filter : java.util.List.of("", "?status=ABSENT")) {
            var response = mvc.perform(request(HttpMethod.GET,"/api/reports/export"+filter)
                    .header("Authorization","Bearer "+account.path("token").asText()))
                    .andExpect(status().isOk()).andReturn().getResponse();
            String csv = response.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
            var rows = csv.lines().skip(1).toList();
            assertEquals(filter.isEmpty()?1200:300,rows.size());
            assertFalse(csv.contains("Outside") || csv.contains("private"));
            var ids = new java.util.HashSet<String>();
            for (String row : rows) {
                String[] cells = row.replace(String.valueOf((char)34), "").split(",");
                assertEquals(6,cells.length);
                assertEquals("CSV Learner",cells[0]);
                int i=Integer.parseInt(cells[4].substring(4));
                assertTrue(i>=0 && i<1200 && ids.add(cells[4]));
                assertEquals(i%12+1,Integer.parseInt(cells[5]));
                assertEquals(i%4==0?"ABSENT":"PRESENT",cells[3]);
                if (!filter.isEmpty()) assertEquals("ABSENT",cells[3]);
            }
        }
    }
}
