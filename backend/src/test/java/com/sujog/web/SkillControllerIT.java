package com.sujog.web;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.UUID;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SkillControllerIT extends IntegrationTestBase {

    @Test
    void anyoneCanListSkillsSeededThroughTheManyToManyBackfill() throws Exception {
        mvc.perform(get("/api/skills"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", hasItem("Python")));
    }

    @Test
    void studentCannotChangeTheCatalogue() throws Exception {
        mvc.perform(post("/api/skills").header("Authorization", bearer("student"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Elixir\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void moderatorCreatesRenamesAndDeletesASkill() throws Exception {
        String moderator = bearer("moderator");
        String name = "Skill-" + UUID.randomUUID().toString().substring(0, 8);

        String created = mvc.perform(post("/api/skills").header("Authorization", moderator)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value(name))
                .andReturn().getResponse().getContentAsString();
        long id = read(created).get("id").asLong();

        mvc.perform(post("/api/skills").header("Authorization", moderator)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"" + name.toLowerCase() + "\"}"))
                .andExpect(status().isConflict());

        mvc.perform(put("/api/skills/" + id).header("Authorization", moderator)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"" + name + "-v2\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(name + "-v2"));

        mvc.perform(delete("/api/skills/" + id).header("Authorization", moderator))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/skills/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void updatingAProfileLinksItsSkills() throws Exception {
        String unique = "Skill-" + UUID.randomUUID().toString().substring(0, 8);
        mvc.perform(put("/api/profile").header("Authorization", bearer("student"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"department\":\"CSE\",\"level\":\"UNDERGRADUATE\",\"cgpa\":3.6,"
                                + "\"skills\":[\"Java\",\"" + unique + "\"],\"interests\":[\"open source\"]}"))
                .andExpect(status().isOk());

        String list = mvc.perform(get("/api/skills")).andReturn().getResponse().getContentAsString();
        long students = 0;
        for (var node : read(list)) {
            if (node.get("name").asText().equals(unique)) {
                students = node.get("students").asLong();
            }
        }
        org.assertj.core.api.Assertions.assertThat(students).isEqualTo(1);
    }
}
