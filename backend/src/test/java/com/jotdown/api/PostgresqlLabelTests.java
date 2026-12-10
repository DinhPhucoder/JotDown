package com.jotdown.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(properties = {
    "spring.datasource.url=${JOTDOWN_TEST_URL}",
    "spring.datasource.username=${JOTDOWN_TEST_USER:postgres}",
    "spring.datasource.password=${JOTDOWN_TEST_PASSWORD}",
    "spring.task.scheduling.enabled=false"
})
@ActiveProfiles("dev")
@AutoConfigureMockMvc
class PostgresqlLabelTests {
    @Autowired MockMvc api;
    @Autowired JdbcTemplate sql;
    @Autowired ObjectMapper json;

    private String login(String email) throws Exception {
        sql.update("DELETE FROM users WHERE email=?", email);
        sql.update("INSERT INTO users(name,email,password) VALUES ('Labels fixture',?,?)", email,
            new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode("password"));
        var response = api.perform(post("/api/v1/auth/login").contentType("application/json")
            .content(json.writeValueAsString(java.util.Map.of("email", email, "password", "password"))))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(response).path("data").path("token").asText();
    }

    @Test
    void labelsKeepSourceDuplicateComparisonAndJavaRenameRules() throws Exception {
        String owner = login("fixture-labels@example.invalid");
        String other = login("fixture-other-labels@example.invalid");
        var result = api.perform(post("/api/v1/labels").header("Authorization", owner)
            .contentType("application/json").content("{\"name\":\"  Café  \"}"))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.name").value("Café"))
            .andReturn().getResponse().getContentAsString();
        long id = json.readTree(result).path("id").asLong();
        api.perform(post("/api/v1/labels").header("Authorization", owner)
            .contentType("application/json").content("{\"name\":\"CAFE\"}"))
            .andExpect(status().isUnprocessableEntity());
        api.perform(post("/api/v1/labels").header("Authorization", other)
            .contentType("application/json").content("{\"name\":\"CAFE\"}"))
            .andExpect(status().isCreated());
        api.perform(put("/api/v1/labels/"+id).header("Authorization", owner)
            .contentType("application/json").content("{\"name\":\"CAFÉ\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Café"));
        api.perform(put("/api/v1/labels/"+id).header("Authorization", other)
            .contentType("application/json").content("{\"name\":\"Other\"}"))
            .andExpect(status().isForbidden());
        api.perform(get("/api/v1/labels").header("Authorization", other))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].name").value("CAFE"));
    }

    @Test
    void filterRoutinePreservesSourceDuplicatePivotsAndOwnerDeletedFilters() throws Exception {
        login("fixture-filter@example.invalid");
        login("fixture-other-filter@example.invalid");
        long owner = sql.queryForObject("SELECT id FROM users WHERE email='fixture-filter@example.invalid'", Long.class);
        long other = sql.queryForObject("SELECT id FROM users WHERE email='fixture-other-filter@example.invalid'", Long.class);
        long label = sql.queryForObject("INSERT INTO labels(user_id,name) VALUES (?,'Filter') RETURNING id", Long.class, owner);
        long active = sql.queryForObject("INSERT INTO notes(user_id,title) VALUES (?,'Active') RETURNING id", Long.class, owner);
        long deleted = sql.queryForObject("INSERT INTO notes(user_id,title,deleted_at) VALUES (?,'Deleted',CURRENT_TIMESTAMP) RETURNING id", Long.class, owner);
        long foreign = sql.queryForObject("INSERT INTO notes(user_id,title) VALUES (?,'Other') RETURNING id", Long.class, other);
        sql.update("INSERT INTO note_labels VALUES (?,?,?),(?,?,?),(?,?,?),(?,?,?)",
            active,label,owner, active,label,other, deleted,label,owner, foreign,label,other);
        assertThat(sql.queryForList("SELECT id FROM sp_Organize_FilterByLabel(?,?)", Long.class, owner,label))
            .containsExactly(active,active);
        assertThat(sql.queryForList("SELECT id FROM sp_Organize_FilterByLabel(?,?)", Long.class, other,label))
            .containsExactly(foreign);
        assertThat(sql.queryForList("SELECT id FROM sp_Organize_FilterByLabel(NULL,?)", Long.class,label)).isEmpty();
    }

    @Test
    void filterRoutineRejectsNegativeIdsAndKeepsNullAndEmptyResults() {
        for (String arguments : new String[]{"-1,1", "1,-1", "NULL,-1", "-1,NULL"}) {
            assertThatThrownBy(() -> sql.queryForList("SELECT * FROM sp_Organize_FilterByLabel(" + arguments + ")"))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class)
                .satisfies(error -> assertThat(((java.sql.SQLException) error.getCause()).getSQLState()).isEqualTo("22003"));
        }
        for (String arguments : new String[]{"NULL,1", "1,NULL", "NULL,NULL", "0,0",
                "9223372036854775807,9223372036854775807"}) {
            assertThat(sql.queryForList("SELECT * FROM sp_Organize_FilterByLabel(" + arguments + ")")).isEmpty();
        }
        for (String arguments : new String[]{"9223372036854775808::bigint,1", "1,9223372036854775808::bigint"}) {
            assertThatThrownBy(() -> sql.queryForList("SELECT * FROM sp_Organize_FilterByLabel(" + arguments + ")"))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class)
                .satisfies(error -> assertThat(((java.sql.SQLException) error.getCause()).getSQLState()).isEqualTo("22003"));
        }
    }

    @Test
    void personalLabelsAttachDetachAndDeleteWithoutLeakingAcrossUsers() throws Exception {
        String owner = login("fixture-pivot@example.invalid");
        String other = login("fixture-other-pivot@example.invalid");
        long user = sql.queryForObject("SELECT id FROM users WHERE email='fixture-pivot@example.invalid'", Long.class);
        long note = sql.queryForObject("INSERT INTO notes(user_id,title) VALUES (?,'Label fixture') RETURNING id", Long.class,user);
        String created = api.perform(post("/api/v1/labels").header("Authorization",owner)
            .contentType("application/json").content("{\"name\":\"Personal\"}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long label = json.readTree(created).path("id").asLong();
        String payload = "{\"label_ids\":["+label+"]}";
        api.perform(post("/api/v1/notes/"+note+"/labels/attach").header("Authorization",other)
            .contentType("application/json").content(payload)).andExpect(status().isForbidden());
        api.perform(post("/api/v1/notes/"+note+"/labels/attach").header("Authorization",owner)
            .contentType("application/json").content(payload)).andExpect(status().isOk());
        api.perform(get("/api/v1/notes/"+note).header("Authorization",owner))
            .andExpect(status().isOk()).andExpect(jsonPath("$.labels[0].name").value("Personal"));
        api.perform(post("/api/v1/notes/"+note+"/labels/detach").header("Authorization",owner)
            .contentType("application/json").content(payload)).andExpect(status().isOk());
        api.perform(get("/api/v1/notes/"+note).header("Authorization",owner))
            .andExpect(status().isOk()).andExpect(jsonPath("$.labels").isEmpty());
        api.perform(post("/api/v1/notes/"+note+"/labels/attach").header("Authorization",owner)
            .contentType("application/json").content(payload)).andExpect(status().isOk());
        api.perform(delete("/api/v1/labels/"+label).header("Authorization",other)).andExpect(status().isForbidden());
        api.perform(delete("/api/v1/labels/"+label).header("Authorization",owner)).andExpect(status().isOk());
        api.perform(get("/api/v1/notes/"+note).header("Authorization",owner))
            .andExpect(status().isOk()).andExpect(jsonPath("$.labels").isEmpty());
    }
}
