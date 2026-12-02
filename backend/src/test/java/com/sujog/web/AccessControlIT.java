package com.sujog.web;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AccessControlIT extends IntegrationTestBase {

    @Test
    void publicCatalogueNeedsNoToken() throws Exception {
        mvc.perform(get("/api/opportunities"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void protectedEndpointWithoutTokenIs401() throws Exception {
        mvc.perform(get("/api/saved")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/stats")).andExpect(status().isUnauthorized());
    }

    @Test
    void forgedTokenIs401() throws Exception {
        mvc.perform(get("/api/saved").header("Authorization", "Bearer not.a.real.token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void studentCannotUseAdminModerationOrContributorEndpoints() throws Exception {
        String student = bearer("student");
        mvc.perform(get("/api/admin/stats").header("Authorization", student)).andExpect(status().isForbidden());
        mvc.perform(get("/api/moderation").header("Authorization", student)).andExpect(status().isForbidden());
        mvc.perform(get("/api/opportunities/mine").header("Authorization", student)).andExpect(status().isForbidden());
    }

    @Test
    void moderatorCannotUseAdminEndpoints() throws Exception {
        mvc.perform(get("/api/admin/users").header("Authorization", bearer("moderator")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("You don't have permission for this"));
    }

    @Test
    void adminCanSeeStatsAndCannotDemoteThemselves() throws Exception {
        String admin = bearer("admin");
        mvc.perform(get("/api/admin/stats").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.users").isNumber());
        String me = mvc.perform(get("/api/auth/me").header("Authorization", admin))
                .andReturn().getResponse().getContentAsString();
        long id = read(me).get("id").asLong();
        mvc.perform(patch("/api/admin/users/" + id + "/role").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"STUDENT\"}"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void unknownRouteIs404NotASignOut() throws Exception {
        mvc.perform(get("/api/does-not-exist").header("Authorization", bearer("student")))
                .andExpect(status().isNotFound());
    }

    @Test
    void wrongHttpMethodIs405() throws Exception {
        mvc.perform(post("/api/meta/overview").header("Authorization", bearer("student")))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void healthAndPrometheusEndpointsAreUp() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/actuator/prometheus")).andExpect(status().isOk());
    }
}
