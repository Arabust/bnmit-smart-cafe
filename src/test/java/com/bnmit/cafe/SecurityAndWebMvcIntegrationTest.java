package com.bnmit.cafe;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityAndWebMvcIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void publicHomeAndMenusEndpointRenderSuccessfully() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("BNMIT Smart Cafe")))
                .andExpect(content().string(containsString("Morning Menu")))
                .andExpect(content().string(containsString("Lunch Menu")))
                .andExpect(content().string(containsString("All-Day Snacks")));

        mockMvc.perform(get("/api/public/menus"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timezone").value("Asia/Kolkata"))
                .andExpect(jsonPath("$.menus.length()").value(3));

        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Continue with Gmail")));

        mockMvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sign up with Gmail")));
    }

    @Test
    void unauthenticatedApiRequestsReturn401() throws Exception {
        mockMvc.perform(get("/api/student/orders"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/analytics"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithUserDetails("arjun@bnmit.in")
    void studentCanAccessStudentApiButBlockedFromStaffAndAdmin() throws Exception {
        mockMvc.perform(get("/api/student/menus"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/student/orders"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/staff/dashboard"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/analytics"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithUserDetails("ravi.staff@bnmit.in")
    void staffCanAccessStaffDashboardButBlockedFromAdmin() throws Exception {
        mockMvc.perform(get("/api/staff/dashboard"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/analytics"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithUserDetails("admin@bnmit.in")
    void adminCanAccessAnalyticsAndCsvExport() throws Exception {
        mockMvc.perform(get("/api/admin/analytics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalOrders").isNumber());
        mockMvc.perform(get("/api/admin/orders/export"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("OrderCode,Token,Date")));
    }

    @Test
    void gmailDemoCreatesVerifiedStudentAndBlocksNonGmail() throws Exception {
        mockMvc.perform(post("/auth/gmail-demo")
                        .with(csrf())
                        .param("email", "demo.student2026@gmail.com")
                        .param("fullName", "Demo Gmail Student"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/student/dashboard"));

        mockMvc.perform(post("/auth/gmail-demo")
                        .with(csrf())
                        .param("email", "notgmail@yahoo.com")
                        .param("source", "/register"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/register"))
                .andExpect(flash().attributeExists("gmailError"));
    }
}
