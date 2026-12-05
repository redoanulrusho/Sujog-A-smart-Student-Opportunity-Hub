package com.sujog.web;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OpportunityFlowIT extends IntegrationTestBase {

    private String newListing(String title) {
        return """
                {"title":"%s","organization":"IT Labs","type":"INTERNSHIP",
                 "description":"Integration test listing","applyUrl":"https://example.org/it",
                 "deadline":"%s","levels":["UNDERGRADUATE"],"departments":["CSE"],
                 "requiredSkills":["Java","Docker"],"tags":["test"]}
                """.formatted(title, LocalDate.now().plusDays(30));
    }

    private long create(String contributor, String title) throws Exception {
        String body = mvc.perform(post("/api/opportunities").header("Authorization", contributor)
                        .contentType(MediaType.APPLICATION_JSON).content(newListing(title)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andReturn().getResponse().getContentAsString();
        return read(body).get("id").asLong();
    }

    private void transition(String moderator, long id, String action) throws Exception {
        mvc.perform(post("/api/moderation/" + id + "/transition").header("Authorization", moderator)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"" + action + "\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void submittedListingIsHiddenUntilVerifiedAndPublished() throws Exception {
        String contributor = bearer("contributor");
        String moderator = bearer("moderator");
        long id = create(contributor, "Flow Internship");

        mvc.perform(get("/api/opportunities/" + id)).andExpect(status().isNotFound());

        transition(moderator, id, "VERIFY");
        transition(moderator, id, "PUBLISH");

        mvc.perform(get("/api/opportunities/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.requiredSkills[0]").value("Java"));
    }

    @Test
    void publishingBeforeVerifyingIsAConflict() throws Exception {
        long id = create(bearer("contributor"), "Skip Step Internship");
        mvc.perform(post("/api/moderation/" + id + "/transition").header("Authorization", bearer("moderator"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"PUBLISH\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void contributorCanUpdateAndDeleteOwnSubmittedListing() throws Exception {
        String contributor = bearer("contributor");
        long id = create(contributor, "Editable Internship");

        mvc.perform(put("/api/opportunities/" + id).header("Authorization", contributor)
                        .contentType(MediaType.APPLICATION_JSON).content(newListing("Edited Internship")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Edited Internship"));

        mvc.perform(delete("/api/opportunities/" + id).header("Authorization", contributor))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/opportunities/" + id).header("Authorization", bearer("moderator")))
                .andExpect(status().isNotFound());
    }

    @Test
    void studentSavesTracksAndRemovesAPublishedListing() throws Exception {
        String moderator = bearer("moderator");
        long id = create(bearer("contributor"), "Trackable Internship");
        transition(moderator, id, "VERIFY");
        transition(moderator, id, "PUBLISH");

        String student = bearer("student");
        mvc.perform(put("/api/saved/" + id).header("Authorization", student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SAVED"));
        mvc.perform(patch("/api/saved/" + id).header("Authorization", student)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"APPLIED\",\"notes\":\"CV sent\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPLIED"))
                .andExpect(jsonPath("$.notes").value("CV sent"));
        mvc.perform(delete("/api/saved/" + id).header("Authorization", student))
                .andExpect(status().isNoContent());
    }

    @Test
    void contributorCannotDeleteAPublishedListingButModeratorCan() throws Exception {
        String contributor = bearer("contributor");
        String moderator = bearer("moderator");
        long id = create(contributor, "Locked Internship");
        transition(moderator, id, "VERIFY");
        transition(moderator, id, "PUBLISH");

        mvc.perform(delete("/api/opportunities/" + id).header("Authorization", contributor))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/opportunities/" + id).header("Authorization", moderator))
                .andExpect(status().isNoContent());
    }

    @Test
    void invalidListingIsRejectedWithFieldErrors() throws Exception {
        mvc.perform(post("/api/opportunities").header("Authorization", bearer("contributor"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"\",\"organization\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.title").exists())
                .andExpect(jsonPath("$.fields.type").exists());
    }
}
