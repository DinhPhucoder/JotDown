package com.jotdown.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import static org.assertj.core.api.Assertions.*;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import com.fasterxml.jackson.databind.ObjectMapper;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "spring.datasource.url=${JOTDOWN_TEST_URL}",
    "spring.datasource.username=${JOTDOWN_TEST_USER:postgres}",
    "spring.datasource.password=${JOTDOWN_TEST_PASSWORD}"
})
@ActiveProfiles("dev")
@AutoConfigureMockMvc
class PostgresqlNotesTests {
    @Autowired JdbcTemplate sql;
    @Autowired MockMvc api;
    @Autowired ObjectMapper json;

    long seed() {
        sql.update("DELETE FROM users WHERE email='fixture-notes@example.invalid'");
        long owner = sql.queryForObject("INSERT INTO users(name,email,password) VALUES('Notes','fixture-notes@example.invalid','fixture') RETURNING id", Long.class);
        return sql.queryForObject("INSERT INTO notes(user_id,title,content,version,updated_at) VALUES(?,'Seed','Seed body',7,TIMESTAMP '2026-01-01') RETURNING id",Long.class,owner);
    }

    @Test
    void noteUpdateTriggerPreservesSourceVersionProtectionPinAndStatementTime() {
        long id = seed();
        sql.update("UPDATE notes SET title='Changed',version=999 WHERE id=?",id);
        assertThat(sql.queryForObject("SELECT version FROM notes WHERE id=?",Long.class,id)).isEqualTo(8);
        sql.update("UPDATE notes SET title='CHÁNGED ',content='SEED BODY ' WHERE id=?",id);
        assertThat(sql.queryForObject("SELECT version FROM notes WHERE id=?",Long.class,id)).isEqualTo(8);
        sql.update("UPDATE notes SET title=? WHERE id=?","CHA\u0301NGED ",id);
        assertThat(sql.queryForObject("SELECT version FROM notes WHERE id=?",Long.class,id)).isEqualTo(8);
        sql.update("UPDATE notes SET content=NULL WHERE id=?",id);
        assertThat(sql.queryForObject("SELECT version FROM notes WHERE id=?",Long.class,id)).isEqualTo(9);
        sql.update("UPDATE notes SET content='',version=999 WHERE id=?",id);
        assertThat(sql.queryForObject("SELECT version FROM notes WHERE id=?",Long.class,id)).isEqualTo(999);
        assertThatThrownBy(() -> sql.update("UPDATE notes SET is_protected=true,password='   ' WHERE id=?",id))
            .hasMessageContaining("Cannot lock note without password.");
        for (String password : new String[]{"\t","\n","\u00a0"}) {
            sql.update("UPDATE notes SET is_protected=true,password=? WHERE id=?",password,id);
            assertThat(sql.queryForObject("SELECT password FROM notes WHERE id=?",String.class,id)).isEqualTo(password);
        }
        sql.update("UPDATE notes SET is_protected=false WHERE id=?",id);
        sql.update("UPDATE notes SET password='supplied',is_pinned=true WHERE id=?",id);
        assertThat(sql.queryForMap("SELECT password,is_pinned,pinned_at IS NOT NULL AS pinned,version,updated_at > TIMESTAMP '2026-01-01' AS refreshed FROM notes WHERE id=?",id))
            .containsEntry("password",null).containsEntry("is_pinned",true).containsEntry("pinned",true).containsEntry("version",999L).containsEntry("refreshed",true);
        sql.update("UPDATE notes SET is_pinned=false WHERE id=?",id);
        assertThat(sql.queryForObject("SELECT pinned_at FROM notes WHERE id=?",java.sql.Timestamp.class,id)).isNull();
    }

    @Test
    void noteApiReturnsTriggerVersionAndTimestampAfterFlushAndReadBack() throws Exception {
        long id = seed();
        sql.update("UPDATE users SET password=? WHERE email='fixture-notes@example.invalid'",
            new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode("fixture-password"));
        String login = api.perform(post("/api/v1/auth/login").contentType("application/json")
            .content("{\"email\":\"fixture-notes@example.invalid\",\"password\":\"fixture-password\"}"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token = json.readTree(login).path("data").path("token").asText();
        String response = api.perform(put("/api/v1/notes/"+id).header("Authorization","Bearer "+token)
            .contentType("application/json").content("{\"version\":7,\"title\":\"Changed\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(8))
            .andReturn().getResponse().getContentAsString();
        String readBack = api.perform(get("/api/v1/notes/"+id).header("Authorization","Bearer "+token))
            .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(8))
            .andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(response)).isEqualTo(json.readTree(readBack));
    }

    @Test
    void sqlNotesLifecyclePreservesDefaultsProtectionPinSoftDeleteAndCascadeRollback() {
        long seedId = seed();
        long owner = sql.queryForObject("SELECT user_id FROM notes WHERE id=?",Long.class,seedId);
        long id = sql.queryForObject("SELECT note_id FROM sp_ManageNotes_Init(?)",Long.class,owner);
        assertThat(sql.queryForMap("SELECT title,content,color,is_pinned,is_protected,version,password FROM notes WHERE id=?",id))
            .containsEntry("title", "").containsEntry("content", "").containsEntry("color", "#ffffff")
            .containsEntry("is_pinned",false).containsEntry("is_protected",false).containsEntry("version",0L).containsEntry("password",null);
        assertThat(sql.queryForObject("SELECT fn_IsNoteProtected(?)",Integer.class,id)).isZero();
        assertThat(sql.queryForObject("SELECT fn_IsNoteProtected(NULL)",Integer.class)).isZero();
        assertThat(sql.queryForObject("SELECT fn_IsNoteProtected(9223372036854775807)",Integer.class)).isZero();
        sql.update("CALL sp_ManageNotes_AutoSave(?,'Changed','Body')",id);
        sql.update("CALL sp_ManageNotes_AutoSave(?,'Changed','Body')",id);
        assertThat(sql.queryForObject("SELECT version FROM notes WHERE id=?",Long.class,id)).isEqualTo(1);
        assertThatThrownBy(() -> sql.update("CALL sp_ManageNotes_AutoSave(?,NULL,'Body')",id)).isInstanceOf(org.springframework.dao.DataAccessException.class);
        sql.update("CALL sp_ChangeNotePassword(?,'erased')",id);
        assertThat(sql.queryForObject("SELECT password FROM notes WHERE id=?",String.class,id)).isNull();
        for (String password : new String[]{null,"","   "}) {
            assertThatThrownBy(() -> sql.update("CALL sp_SetNotePassword(?,?)",id,password)).hasMessageContaining("Cannot lock note without password.");
        }
        sql.update("CALL sp_SetNotePassword(?,'exact-secret')",id);
        sql.update("CALL sp_ChangeNotePassword(?,'replacement')",id);
        assertThat(sql.queryForObject("SELECT fn_IsNoteProtected(?)",Integer.class,id)).isEqualTo(1);
        assertThat(sql.queryForObject("SELECT password FROM notes WHERE id=?",String.class,id)).isEqualTo("replacement");
        sql.update("CALL sp_RemoveNotePassword(?)",id);
        assertThat(sql.queryForObject("SELECT fn_IsNoteProtected(?)",Integer.class,id)).isZero();
        sql.update("CALL sp_Organize_TogglePin(?)",id);
        assertThat(sql.queryForMap("SELECT is_pinned,pinned_at IS NOT NULL AS pinned,version FROM notes WHERE id=?",id))
            .containsEntry("is_pinned",true).containsEntry("pinned",true).containsEntry("version",1L);
        sql.update("CALL sp_Organize_TogglePin(?)",id);
        sql.update("CALL sp_UI_UpdateNoteColor(?,'x')",id);
        assertThatThrownBy(() -> sql.update("CALL sp_UI_UpdateNoteColor(?,?)",id,"12345678")).isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThatThrownBy(() -> sql.update("CALL sp_SetNotePassword(?,?)",id,"x".repeat(256))).isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThatThrownBy(() -> sql.update("CALL sp_ManageNotes_AutoSave(?,?,'body')",id,"x".repeat(256))).isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThatThrownBy(() -> sql.update("CALL sp_ManageNotes_AutoSave(?,'title',?)",id,"x".repeat(65536))).isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThat(sql.queryForMap("SELECT color,pinned_at,version FROM notes WHERE id=?",id))
            .containsEntry("color","x").containsEntry("pinned_at",null).containsEntry("version",1L);
        sql.update("CALL sp_SetNotePassword(?,'still-protected')",id);
        sql.update("INSERT INTO note_attachments(note_id,file_url) VALUES(?,'https://example.invalid/fixture.png')",id);
        sql.update("DELETE FROM users WHERE email='fixture-notes-recipient@example.invalid'");
        long receiver=sql.queryForObject("INSERT INTO users(name,email,password) VALUES('Recipient','fixture-notes-recipient@example.invalid','fixture') RETURNING id",Long.class);
        long label=sql.queryForObject("INSERT INTO labels(user_id,name) VALUES(?,'Fixture') RETURNING id",Long.class,owner);
        sql.update("INSERT INTO note_labels(note_id,label_id,user_id) VALUES(?,?,?)",id,label,owner);
        sql.update("INSERT INTO note_shares(note_id,sender_id,receiver_id) VALUES(?,?,?)",id,owner,receiver);
        sql.update("CALL sp_ManageNotes_Delete(?)",id);
        sql.update("CALL sp_ManageNotes_Delete(?)",id);
        sql.update("CALL sp_ManageNotes_AutoSave(?,'ignored','ignored')",id);
        assertThat(sql.queryForObject("SELECT fn_IsNoteProtected(?)",Integer.class,id)).isEqualTo(1);
        assertThat(sql.queryForMap("SELECT title,version FROM notes WHERE id=?",id)).containsEntry("title","Changed").containsEntry("version",1L);
        assertThat(sql.queryForObject("SELECT count(*) FROM note_attachments WHERE note_id=? AND deleted_at IS NULL",Integer.class,id)).isEqualTo(1);
        assertThat(sql.queryForObject("SELECT count(*) FROM note_shares WHERE note_id=? AND deleted_at IS NULL",Integer.class,id)).isEqualTo(1);
        assertThat(sql.queryForObject("SELECT count(*) FROM note_labels WHERE note_id=?",Integer.class,id)).isEqualTo(1);
        assertThat(sql.queryForList("SELECT id FROM sp_ManageNotes_GetHome(?)",Long.class,owner)).containsExactly(seedId);
        new org.springframework.transaction.support.TransactionTemplate(new org.springframework.jdbc.datasource.DataSourceTransactionManager(sql.getDataSource()))
            .executeWithoutResult(tx -> {
                sql.update("DELETE FROM notes WHERE id=?",id);
                assertThat(sql.queryForObject("SELECT count(*) FROM note_attachments WHERE note_id=?",Integer.class,id)).isZero();
                assertThat(sql.queryForObject("SELECT count(*) FROM note_shares WHERE note_id=?",Integer.class,id)).isZero();
                assertThat(sql.queryForObject("SELECT count(*) FROM note_labels WHERE note_id=?",Integer.class,id)).isZero();
                tx.setRollbackOnly();
            });
        assertThat(sql.queryForObject("SELECT count(*) FROM note_attachments WHERE note_id=?",Integer.class,id)).isEqualTo(1);
        assertThat(sql.queryForObject("SELECT count(*) FROM note_shares WHERE note_id=?",Integer.class,id)).isEqualTo(1);
        assertThat(sql.queryForObject("SELECT count(*) FROM note_labels WHERE note_id=?",Integer.class,id)).isEqualTo(1);
    }

    @Test
    void searchKeepsWildcardsNullFilteringAndSourceDescendingNullOrder() {
        long id = seed();
        long owner = sql.queryForObject("SELECT user_id FROM notes WHERE id=?",Long.class,id);
        long pinned = sql.queryForObject("INSERT INTO notes(user_id,title,content,is_pinned,pinned_at,updated_at) VALUES(?,'Café','search body',true,TIMESTAMP '2026-01-01',TIMESTAMP '2026-01-03') RETURNING id",Long.class,owner);
        long nullPin = sql.queryForObject("INSERT INTO notes(user_id,title,content,is_pinned,pinned_at,updated_at) VALUES(?,'Cafe','other body',true,NULL,TIMESTAMP '2026-01-04') RETURNING id",Long.class,owner);
        sql.update("INSERT INTO notes(user_id,title,deleted_at) VALUES(?,'Deleted',TIMESTAMP '2026-01-05')",owner);
        assertThat(sql.queryForList("SELECT id FROM sp_ManageNotes_GetHome(?)",Long.class,owner)).containsExactly(pinned,nullPin,id);
        assertThat(sql.queryForList("SELECT id FROM sp_Organize_Search(?,'CAFÉ')",Long.class,owner)).containsExactly(nullPin,pinned);
        assertThat(sql.queryForList("SELECT id FROM sp_Organize_Search(?,'C_f%')",Long.class,owner)).containsExactly(nullPin,pinned);
        assertThat(sql.queryForList("SELECT id FROM sp_Organize_Search(?,'')",Long.class,owner)).containsExactly(nullPin,pinned,id);
        assertThat(sql.queryForList("SELECT id FROM sp_Organize_Search(?,NULL)",Long.class,owner)).isEmpty();
        assertThat(sql.queryForList("SELECT id FROM sp_Organize_Search(NULL,'%')",Long.class)).isEmpty();
        assertThatThrownBy(() -> sql.queryForList("SELECT * FROM sp_Organize_Search(?,?)",owner,"x".repeat(256))).isInstanceOf(org.springframework.dao.DataAccessException.class);
    }

    @Test
    void nativeNoteRoutinesRejectNegativeSourceUnsignedIds() {
        for (String statement : new String[]{
            "SELECT fn_IsNoteProtected(-1::bigint)",
            "SELECT * FROM sp_ManageNotes_Init(-1::bigint)",
            "SELECT * FROM sp_ManageNotes_GetHome(-1::bigint)",
            "SELECT * FROM sp_Organize_Search(-1::bigint,'x')",
            "CALL sp_ManageNotes_AutoSave(-1::bigint,'x','x')",
            "CALL sp_ManageNotes_Delete(-1::bigint)",
            "CALL sp_ChangeNotePassword(-1::bigint,'x')",
            "CALL sp_RemoveNotePassword(-1::bigint)",
            "CALL sp_SetNotePassword(-1::bigint,'x')",
            "CALL sp_Organize_TogglePin(-1::bigint)",
            "CALL sp_UI_UpdateNoteColor(-1::bigint,'x')"
        }) {
            assertThatThrownBy(() -> sql.execute(statement)).isInstanceOf(org.springframework.dao.DataAccessException.class)
                .satisfies(error -> assertThat(((java.sql.SQLException)error.getCause()).getSQLState()).isEqualTo("22003"));
        }
    }

    @Test
    void sqlNoteDefaultsAndUpdatesUseCurrentStatementInsideLongTransaction() {
        long id = seed();
        long owner = sql.queryForObject("SELECT user_id FROM notes WHERE id=?",Long.class,id);
        new org.springframework.transaction.support.TransactionTemplate(new org.springframework.jdbc.datasource.DataSourceTransactionManager(sql.getDataSource()))
            .executeWithoutResult(tx -> {
                sql.execute("SELECT pg_sleep(2.1)");
                assertThat(sql.queryForObject("INSERT INTO notes(user_id,title) VALUES(?,'Time') RETURNING created_at=date_trunc('second',statement_timestamp() AT TIME ZONE 'UTC')",Boolean.class,owner)).isTrue();
                sql.update("UPDATE notes SET title=title WHERE id=?",id);
                assertThat(sql.queryForObject("SELECT updated_at=date_trunc('second',statement_timestamp() AT TIME ZONE 'UTC') FROM notes WHERE id=?",Boolean.class,id)).isTrue();
                tx.setRollbackOnly();
            });
    }

    String login(String email) throws Exception {
        String response = api.perform(post("/api/v1/auth/login").contentType("application/json")
            .content(json.writeValueAsString(java.util.Map.of("email",email,"password","fixture-password"))))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readTree(response).path("data").path("token").asText();
    }

    @Test
    void apiNotesCrudOwnershipLockPinAndStaleVersionKeepExistingContract() throws Exception {
        seed();
        String hash = new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode("fixture-password");
        sql.update("UPDATE users SET password=? WHERE email='fixture-notes@example.invalid'",hash);
        sql.update("DELETE FROM users WHERE email='fixture-outsider-notes@example.invalid'");
        sql.update("INSERT INTO users(name,email,password) VALUES('Outsider','fixture-outsider-notes@example.invalid',?)",hash);
        String owner = "Bearer "+login("fixture-notes@example.invalid");
        String outsider = "Bearer "+login("fixture-outsider-notes@example.invalid");
        String created = api.perform(post("/api/v1/notes").header("Authorization",owner).contentType("application/json")
            .content("{\"title\":\"API fixture\",\"content\":\"Private body\"}"))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.version").value(1))
            .andReturn().getResponse().getContentAsString();
        long id=json.readTree(created).path("id").asLong();
        String initialRead=api.perform(get("/api/v1/notes/"+id).header("Authorization",owner)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(created)).isEqualTo(json.readTree(initialRead));
        for (var request : java.util.List.of(get("/api/v1/notes/"+id),delete("/api/v1/notes/"+id),put("/api/v1/notes/"+id).contentType("application/json").content("{\"version\":1,\"title\":\"forbidden\"}"))) {
            api.perform(request.header("Authorization",outsider)).andExpect(status().isForbidden());
        }
        String pinned=api.perform(put("/api/v1/notes/"+id).header("Authorization",owner).contentType("application/json")
            .content("{\"version\":1,\"is_pinned\":true,\"is_protected\":true,\"password\":\"note-secret\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.is_pinned").value(true)).andExpect(jsonPath("$.pinned_at").isNotEmpty())
            .andExpect(jsonPath("$.is_protected").value(true)).andExpect(jsonPath("$.version").value(2))
            .andReturn().getResponse().getContentAsString();
        String afterPin=api.perform(get("/api/v1/notes/"+id).header("Authorization",owner)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(pinned)).isEqualTo(json.readTree(afterPin));
        assertThat(json.readTree(afterPin).path("content").asText()).isNotEqualTo("Private body");
        api.perform(post("/api/v1/notes/"+id+"/verify-password").header("Authorization",owner).contentType("application/json").content("{\"password\":\"wrong\"}")).andExpect(status().isForbidden());
        api.perform(post("/api/v1/notes/"+id+"/verify-password").header("Authorization",owner).contentType("application/json").content("{\"password\":\"note-secret\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.note.content").value("Private body"));
        api.perform(put("/api/v1/notes/"+id).header("Authorization",owner).contentType("application/json").content("{\"version\":1,\"title\":\"stale\"}"))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.server_version").value(2));
        api.perform(put("/api/v1/notes/"+id).header("Authorization",owner).contentType("application/json").content("{\"version\":2,\"is_pinned\":false,\"is_protected\":false}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.pinned_at").isEmpty()).andExpect(jsonPath("$.is_protected").value(false)).andExpect(jsonPath("$.content").value("Private body"));
        api.perform(delete("/api/v1/notes/"+id).header("Authorization",owner)).andExpect(status().isOk());
        api.perform(get("/api/v1/notes/"+id).header("Authorization",owner)).andExpect(status().isNotFound());
    }
}
