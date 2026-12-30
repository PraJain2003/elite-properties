package com.eliteproperties;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** End-to-end checks of the REST API against an in-memory database. Tests run in order and share state. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ApiIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    static String userToken, adminToken, propertyId;

    private JsonNode body(org.springframework.test.web.servlet.ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString());
    }

    @Test @Order(1)
    void publicListingsAreServedWithoutLogin() throws Exception {
        JsonNode b = body(mvc.perform(get("/api/products/list")).andExpect(status().isOk())
                .andExpect(jsonPath("$.property", hasSize(7))));
        propertyId = b.get("property").get(0).get("_id").asText();
    }

    @Test @Order(2)
    void filtersAndSortingWork() throws Exception {
        mvc.perform(get("/api/products/list?availability=rent&sort=price-low"))
                .andExpect(jsonPath("$.property", hasSize(3)))
                .andExpect(jsonPath("$.property[0].price", lessThanOrEqualTo(42000)));
        mvc.perform(get("/api/products/list?availability=buy&location=mumbai&bedrooms=3"))
                .andExpect(jsonPath("$.property", hasSize(1)));
        mvc.perform(get("/api/products/list?minPrice=10&maxPrice=1")).andExpect(status().isBadRequest());
    }

    @Test @Order(3)
    void registerLoginAndProfile() throws Exception {
        String reg = "{\"name\":\"Ann\",\"email\":\"ann@test.com\",\"password\":\"Passw0rd!x\"}";
        mvc.perform(post("/api/users/register").contentType(MediaType.APPLICATION_JSON).content(reg))
                .andExpect(status().isOk()).andExpect(cookie().httpOnly("user_refresh", true));
        mvc.perform(post("/api/users/register").contentType(MediaType.APPLICATION_JSON).content(reg))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/users/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"ann@test.com\",\"password\":\"wrong-pass\"}")).andExpect(status().isUnauthorized());
        userToken = body(mvc.perform(post("/api/users/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"ann@test.com\",\"password\":\"Passw0rd!x\"}")).andExpect(status().isOk())).get("token").asText();
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + userToken))
                .andExpect(jsonPath("$.email").value("ann@test.com")).andExpect(jsonPath("$.passwordHash").doesNotExist());
        mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
    }

    @Test @Order(4)
    void adminEndpointsRequireAdminRole() throws Exception {
        mvc.perform(get("/api/admin/stats/overview")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/stats/overview").header("Authorization", "Bearer " + userToken)).andExpect(status().isForbidden());
        mvc.perform(post("/api/users/admin").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"ann@test.com\",\"password\":\"Passw0rd!x\"}")).andExpect(status().isUnauthorized());
        adminToken = body(mvc.perform(post("/api/users/admin").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@test.com\",\"password\":\"AdminPass123\"}")).andExpect(status().isOk())).get("token").asText();
        mvc.perform(get("/api/admin/stats/overview").header("Authorization", "Bearer " + adminToken))
                .andExpect(jsonPath("$.data.totalProperties").value(7));
    }

    @Test @Order(5)
    void memberListingNeedsApprovalThenGoesPublic() throws Exception {
        String id = body(mvc.perform(multipart("/api/user/properties").param("title", "Ann Flat").param("location", "Pune")
                .param("price", "5000000").param("beds", "2").param("baths", "2").param("sqft", "900")
                .param("type", "Flat").param("availability", "buy").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.property.status").value("pending"))).get("property").get("_id").asText();
        mvc.perform(get("/api/products/single/" + id)).andExpect(status().isNotFound());
        mvc.perform(put("/api/admin/properties/" + id + "/approve").contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":0}")
                .header("Authorization", "Bearer " + adminToken)).andExpect(jsonPath("$.property.status").value("active"));
        mvc.perform(get("/api/products/single/" + id)).andExpect(status().isOk());
    }

    @Test @Order(6)
    void uploadsAreValidatedByContentNotName() throws Exception {
        MockMultipartFile fake = new MockMultipartFile("image1", "x.png", "image/png", "<script>alert(1)</script>".getBytes());
        mvc.perform(multipart("/api/products/add").file(fake).param("title", "T").param("location", "L").param("price", "1")
                .param("beds", "1").param("baths", "1").param("sqft", "1").param("type", "Flat").param("purpose", "sale")
                .header("Authorization", "Bearer " + adminToken)).andExpect(status().isBadRequest());
    }

    @Test @Order(7)
    void appointmentsPreventDoubleBookingAndEnforceTransitions() throws Exception {
        String date = java.time.LocalDate.now().plusDays(5).toString();
        String req = "{\"propertyId\":\"" + propertyId + "\",\"date\":\"" + date + "\",\"time\":\"10:00\",\"name\":\"Guest\",\"email\":\"g@x.com\",\"phone\":\"+91 98765 43210\"}";
        String apptId = body(mvc.perform(post("/api/appointments/schedule").contentType(MediaType.APPLICATION_JSON).content(req))
                .andExpect(status().isOk())).get("appointment").get("_id").asText();
        mvc.perform(post("/api/appointments/schedule").contentType(MediaType.APPLICATION_JSON).content(req)).andExpect(status().isConflict());
        mvc.perform(put("/api/admin/appointments/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"appointmentId\":\"" + apptId + "\",\"status\":\"completed\"}")
                .header("Authorization", "Bearer " + adminToken)).andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/appointments/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"appointmentId\":\"" + apptId + "\",\"status\":\"confirmed\"}")
                .header("Authorization", "Bearer " + adminToken)).andExpect(jsonPath("$.appointment.status").value("confirmed"));
    }

    @Test @Order(8)
    void enquiriesAndActivityLogs() throws Exception {
        mvc.perform(post("/api/forms/submit").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Bo\",\"email\":\"bo@x.com\",\"message\":\"Hello there\",\"propertyId\":\"" + propertyId + "\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/admin/leads").header("Authorization", "Bearer " + adminToken))
                .andExpect(jsonPath("$.leads", hasSize(1)));
        mvc.perform(get("/api/admin/activity-logs?action=ENQUIRY_SUBMITTED").header("Authorization", "Bearer " + adminToken))
                .andExpect(jsonPath("$.pagination.total").value(1));
        mvc.perform(get("/api/admin/activity-logs/export").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andExpect(header().string("X-Export-Truncated", "false"));
    }

    @Test @Order(9)
    void suspendedUsersAreLockedOut() throws Exception {
        JsonNode users = body(mvc.perform(get("/api/admin/users?search=ann").header("Authorization", "Bearer " + adminToken)));
        String id = users.get("users").get(0).get("_id").asText();
        long v = users.get("users").get(0).get("version").asLong();
        mvc.perform(put("/api/admin/users/" + id + "/ban").contentType(MediaType.APPLICATION_JSON)
                .content("{\"expectedVersion\":" + v + ",\"reason\":\"abuse\"}").header("Authorization", "Bearer " + adminToken))
                .andExpect(jsonPath("$.user.status").value("banned"));
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + userToken)).andExpect(status().isUnauthorized());
    }
}
