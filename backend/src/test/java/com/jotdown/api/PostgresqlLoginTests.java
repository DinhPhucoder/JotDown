package com.jotdown.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import com.fasterxml.jackson.databind.ObjectMapper;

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
class PostgresqlLoginTests {
    @Autowired MockMvc api;
    @Autowired JdbcTemplate sql;
    @Autowired ObjectMapper json;

    @Test
    void migratedLaravelHashCanLoginAndPreferencesRoundTrip() throws Exception {
        sql.update("DELETE FROM users WHERE email = ?", "fixture-login@example.invalid");
        // Synthetic bcrypt in Laravel $2y$ format; no production data.
        sql.update("INSERT INTO users(name,email,password,preferences) VALUES (?,?,?,?::json)",
            "Fixture", "fixture-login@example.invalid", new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(12).encode("password").replace("$2a$", "$2y$"), "{\"theme\":\"dark\"}");
        api.perform(post("/api/v1/auth/login").contentType("application/json")
            .content("{\"email\":\"fixture-login@example.invalid\",\"password\":\"wrong\"}"))
            .andExpect(status().isUnauthorized());
        String body = api.perform(post("/api/v1/auth/login").contentType("application/json")
            .content("{\"email\":\"FIXTURE-LOGIN@example.invalid\",\"password\":\"password\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.user.preferences.theme").value("dark"))
            .andReturn().getResponse().getContentAsString();
        String token = json.readTree(body).path("data").path("token").asText();
        api.perform(put("/api/v1/auth/preferences").header("Authorization", "Bearer " + token)
            .contentType("application/json").content("{\"preferences\":{\"theme\":\"light\",\"nested\":{\"enabled\":true}}}"))
            .andExpect(status().isOk());
        api.perform(get("/api/v1/auth/user").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.user.preferences.nested.enabled").value(true))
            .andExpect(jsonPath("$.data.user.preferences.theme").value("light"));
    }

    @Test
    void sqlRegistrationAndPasswordChangePreserveSuppliedValuesAndNullDefaults() {
        sql.update("DELETE FROM users WHERE email = ?", "fixture-routine@example.invalid");
        sql.execute("CALL sp_RegisterUser('Routine fixture','fixture-routine@example.invalid','unchanged-hash')");
        var before = sql.queryForMap("SELECT id,password,preferences,created_at,updated_at,email_verified_at FROM users WHERE email='fixture-routine@example.invalid'");
        assertThat(before).containsEntry("password", "unchanged-hash").containsEntry("preferences", null)
            .containsEntry("created_at", null).containsEntry("updated_at", null).containsEntry("email_verified_at", null);
        long id = ((Number) before.get("id")).longValue();
        sql.execute("CALL sp_ChangeUserPassword(" + id + ",'changed-hash')");
        assertThat(sql.queryForMap("SELECT password,updated_at FROM users WHERE id=" + id))
            .containsEntry("password", "changed-hash").containsEntry("updated_at", null);
        sql.execute("CALL sp_ChangeUserPassword(9223372036854775807,'missing')");
        assertThatThrownBy(() -> sql.execute("CALL sp_RegisterUser('Duplicate','FIXTURE-ROUTINE@example.invalid ','x')"))
            .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
        assertThat(sql.queryForObject("SELECT fn_CheckUserExists('FÍXTURE-routine@example.invalid ')",Integer.class)).isEqualTo(1);
        assertThat(sql.queryForObject("SELECT fn_CheckUserExists(NULL)",Integer.class)).isZero();
        assertThat(sql.queryForObject("SELECT fn_CheckUserExists('missing@example.invalid')",Integer.class)).isZero();
        assertThat(sql.queryForObject("SELECT fn_IsEmailVerified('fixture-routine@example.invalid')",Integer.class)).isZero();
        sql.update("UPDATE users SET email_verified_at=TIMESTAMP '2026-01-01 00:00:00' WHERE id=?", id);
        assertThat(sql.queryForObject("SELECT fn_IsEmailVerified('FIXTURE-routine@example.invalid ')",Integer.class)).isEqualTo(1);
        assertThat(sql.queryForObject("SELECT fn_IsEmailVerified(NULL)",Integer.class)).isZero();
        assertThat(sql.queryForObject("SELECT fn_IsEmailVerified('missing@example.invalid')",Integer.class)).isZero();
    }

    @Test
    void userRoutineArgumentsEnforceSourceCharacterBoundsBeforeLookup() {
        for (String function : new String[]{"fn_CheckUserExists", "fn_IsEmailVerified"}) {
            assertThat(sql.queryForObject("SELECT " + function + "(repeat('x',255))", Integer.class)).isZero();
            assertThat(sql.queryForObject("SELECT " + function + "(repeat('😀',255))", Integer.class)).isZero();
            assertThat(sql.queryForObject("SELECT " + function + "(repeat('x',255)||' ')", Integer.class)).isZero();
            for (String value : new String[]{"repeat('x',256)", "repeat('😀',256)"}) {
                assertThatThrownBy(() -> sql.execute("SELECT " + function + "(" + value + ")"))
                    .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class)
                    .hasRootCauseInstanceOf(java.sql.SQLException.class)
                    .satisfies(error -> assertThat(((java.sql.SQLException) error.getCause()).getSQLState()).isEqualTo("22001"));
            }
            assertThat(sql.queryForObject("SELECT " + function + "(NULL)", Integer.class)).isZero();
        }
    }

    @Test
    void passwordRoutineEnforcesSourceLengthEvenForMissingAndNullUsers() {
        sql.execute("CALL sp_ChangeUserPassword(9223372036854775807,repeat('x',255))");
        sql.execute("CALL sp_ChangeUserPassword(9223372036854775807,repeat('x',255)||' ')");
        sql.execute("CALL sp_ChangeUserPassword(NULL,NULL)");
        sql.execute((org.springframework.jdbc.core.ConnectionCallback<Void>) connection -> {
            try (var statement = connection.createStatement()) {
                statement.execute("SET plan_cache_mode=force_generic_plan");
                try {
                    for (String id : new String[]{"9223372036854775807", "NULL"}) {
                        assertThatThrownBy(() -> statement.execute("CALL sp_ChangeUserPassword(" + id + ",repeat('x',256))"))
                            .isInstanceOf(java.sql.SQLException.class)
                            .satisfies(error -> assertThat(((java.sql.SQLException) error).getSQLState()).isEqualTo("22001"));
                    }
                } finally {
                    statement.execute("RESET plan_cache_mode");
                }
            }
            return null;
        });
    }

    @Test
    void settingsRoutineKeepsMysqlJsonStringsNullsAndPathSemantics() throws Exception {
        sql.update("DELETE FROM users WHERE email=?", "fixture-settings@example.invalid");
        sql.execute("CALL sp_RegisterUser('Settings','fixture-settings@example.invalid','x')");
        long id = sql.queryForObject("SELECT id FROM users WHERE email='fixture-settings@example.invalid'", Long.class);
        sql.execute("CALL sp_UI_UpdateSettings(" + id + ",'theme','dark')");
        sql.execute("CALL sp_UI_UpdateSettings(" + id + ",'missing.enabled','true')");
        assertThat(json.readTree(sql.queryForObject("SELECT preferences::text FROM users WHERE id="+id,String.class)))
            .isEqualTo(json.readTree("{\"theme\":\"dark\"}"));
        sql.update("UPDATE users SET preferences=?::json WHERE id=?", "{\"nested\":{},\"arr\":[1]}", id);
        sql.execute("CALL sp_UI_UpdateSettings(" + id + ",'nested.enabled','true')");
        sql.execute("CALL sp_UI_UpdateSettings(" + id + ",'arr[3]','x')");
        assertThat(json.readTree(sql.queryForObject("SELECT preferences::text FROM users WHERE id="+id,String.class)))
            .isEqualTo(json.readTree("{\"nested\":{\"enabled\":\"true\"},\"arr\":[1,\"x\"]}"));
        sql.execute("CALL sp_UI_UpdateSettings("+id+",NULL,'x')");
        assertThat(sql.queryForObject("SELECT preferences IS NULL FROM users WHERE id="+id,Boolean.class)).isTrue();
        for (String root : new String[]{"null","42","[]"}) {
            sql.update("UPDATE users SET preferences=?::json WHERE id=?",root,id);
            sql.execute("CALL sp_UI_UpdateSettings("+id+",'theme','dark')");
            assertThat(json.readTree(sql.queryForObject("SELECT preferences::text FROM users WHERE id="+id,String.class)))
                .isEqualTo(json.readTree(root));
        }
        sql.update("UPDATE users SET preferences='{}' WHERE id=?",id);
        sql.execute("CALL sp_UI_UpdateSettings("+id+",'theme',NULL)");
        assertThat(json.readTree(sql.queryForObject("SELECT preferences::text FROM users WHERE id="+id,String.class)))
            .isEqualTo(json.readTree("{\"theme\":null}"));
        assertThatThrownBy(() -> sql.execute("CALL sp_UI_UpdateSettings("+id+",'*','x')"))
            .isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThat(json.readTree(sql.queryForObject("SELECT preferences::text FROM users WHERE id="+id,String.class)))
            .isEqualTo(json.readTree("{\"theme\":null}"));
        sql.execute("CALL sp_UI_UpdateSettings(9223372036854775807,'*','missing-row-no-op')");
    }
}
