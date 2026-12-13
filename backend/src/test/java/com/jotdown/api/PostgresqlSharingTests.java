package com.jotdown.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import com.fasterxml.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "spring.datasource.url=${JOTDOWN_TEST_URL}",
    "spring.datasource.username=${JOTDOWN_TEST_USER:postgres}",
    "spring.datasource.password=${JOTDOWN_TEST_PASSWORD}",
    "spring.task.scheduling.enabled=false"
})
@ActiveProfiles("dev")
@AutoConfigureMockMvc
class PostgresqlSharingTests {
    @Autowired JdbcTemplate sql;
    @Autowired MockMvc api;
    @Autowired ObjectMapper json;
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    com.jotdown.api.service.MailService mailService;
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    com.jotdown.api.service.PusherService pusherService;

    @BeforeEach
    void fixtures() {
        sql.update("DELETE FROM users WHERE id BETWEEN 610001 AND 610004");
        for (int i=1; i<=4; i++) {
            sql.update("INSERT INTO users(id,name,email,password) VALUES(?,?,?,?)", 610000+i,
                "Sharing "+i, "sharing"+i+"@example.invalid",
                new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(4).encode("password"));
        }
        sql.update("INSERT INTO notes(id,user_id,title,content,version) VALUES(620001,610001,'Shared fixture','Body',1)");
        sql.update("INSERT INTO note_shares(id,note_id,sender_id,receiver_id,permission,created_at,updated_at) VALUES(640001,620001,610001,610002,'READ',TIMESTAMP '2026-01-01 00:00:00',TIMESTAMP '2026-01-01 00:00:00')");
    }

    @Test
    void recipientRoutineReturnsSourceColumnsAndExcludesDeletedNotesAndShares() {
        var rows=sql.queryForList("SELECT * FROM sp_GetRecipientSharedNotes(610002::bigint)");
        assertThat(rows).hasSize(1);
        assertThat(rows.getFirst()).containsEntry("note_id",620001L).containsEntry("title","Shared fixture")
            .containsEntry("content","Body").containsEntry("shared_by_name","Sharing 1")
            .containsEntry("shared_by_email","sharing1@example.invalid").containsEntry("permission","READ");
        assertThat(rows.getFirst().keySet()).containsExactly("note_id","title","content","shared_by_name","shared_by_email","permission","shared_at");
        sql.update("UPDATE note_shares SET deleted_at=NOW() WHERE id=640001");
        assertThat(sql.queryForList("SELECT * FROM sp_GetRecipientSharedNotes(610002::bigint)")).isEmpty();
        sql.update("UPDATE note_shares SET deleted_at=NULL WHERE id=640001");
        sql.update("UPDATE notes SET deleted_at=NOW() WHERE id=620001");
        assertThat(sql.queryForList("SELECT * FROM sp_GetRecipientSharedNotes(610002::bigint)")).isEmpty();
    }

    @Test
    void revokeRoutineRequiresActiveOwnerAndRollsBackWithCaller() {
        assertThatThrownBy(() -> sql.execute("CALL sp_RevokeAllShares(620001::bigint,610004::bigint)"))
            .hasMessageContaining("You do not have permission to perform this action.");
        assertThat(sql.queryForList("SELECT * FROM sp_GetRecipientSharedNotes(610002::bigint)")).hasSize(1);
        new org.springframework.transaction.support.TransactionTemplate(
            new org.springframework.jdbc.datasource.DataSourceTransactionManager(sql.getDataSource())).executeWithoutResult(tx -> {
                sql.execute("CALL sp_RevokeAllShares(620001::bigint,610001::bigint)");
                assertThat(sql.queryForList("SELECT * FROM sp_GetRecipientSharedNotes(610002::bigint)")).isEmpty();
                tx.setRollbackOnly();
            });
        assertThat(sql.queryForList("SELECT * FROM sp_GetRecipientSharedNotes(610002::bigint)")).hasSize(1);
        sql.execute("CALL sp_RevokeAllShares(620001::bigint,610001::bigint)");
        assertThat(sql.queryForList("SELECT * FROM sp_GetRecipientSharedNotes(610002::bigint)")).isEmpty();
        sql.update("UPDATE notes SET deleted_at=NOW() WHERE id=620001");
        assertThatThrownBy(() -> sql.execute("CALL sp_RevokeAllShares(620001::bigint,610001::bigint)"))
            .hasMessageContaining("You do not have permission to perform this action.");
    }

    @Test
    void validatedShareRestoresSameIdentityAndPreservesCreationTime() {
        sql.update("UPDATE note_shares SET deleted_at=NOW() WHERE id=640001");
        sql.execute("CALL sp_ShareNoteWithValidation(620001::bigint,610001::bigint,'SHÁRING2@example.invalid ','edit')");
        assertThat(sql.queryForMap("SELECT id,permission,deleted_at,created_at FROM note_shares WHERE id=640001"))
            .containsEntry("id",640001L).containsEntry("permission","EDIT").containsEntry("deleted_at",null)
            .containsEntry("created_at",java.sql.Timestamp.valueOf("2026-01-01 00:00:00"));
        sql.execute("CALL sp_ShareNoteWithValidation(620001::bigint,610001::bigint,'sharing2@example.invalid','1')");
        assertThat(sql.queryForObject("SELECT permission FROM note_shares WHERE id=640001",String.class)).isEqualTo("READ");
        new org.springframework.transaction.support.TransactionTemplate(
            new org.springframework.jdbc.datasource.DataSourceTransactionManager(sql.getDataSource())).executeWithoutResult(tx -> {
                sql.execute("CALL sp_ShareNoteWithValidation(620001::bigint,610001::bigint,'sharing2@example.invalid','2')");
                assertThat(sql.queryForObject("SELECT permission FROM note_shares WHERE id=640001",String.class)).isEqualTo("EDIT");
                tx.setRollbackOnly();
            });
        assertThat(sql.queryForObject("SELECT permission FROM note_shares WHERE id=640001",String.class)).isEqualTo("READ");
        sql.execute("CALL sp_ShareNoteWithValidation(620001::bigint,610001::bigint,'sharing3@example.invalid','EDIT')");
        assertThat(sql.queryForList("SELECT * FROM sp_GetRecipientSharedNotes(610003::bigint)")).hasSize(1);
        assertThatThrownBy(() -> sql.execute("CALL sp_ShareNoteWithValidation(620001::bigint,610001::bigint,'sharing2@example.invalid','invalid')"))
            .isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThatThrownBy(() -> sql.execute("CALL sp_ShareNoteWithValidation(0::bigint,610004::bigint,'missing@example.invalid','READ')"))
            .hasMessageContaining("Email does not exist in the system.");
        assertThatThrownBy(() -> sql.execute("CALL sp_ShareNoteWithValidation(0::bigint,610004::bigint,'sharing2@example.invalid','READ')"))
            .hasMessageContaining("Note does not exist or has been deleted.");
        assertThatThrownBy(() -> sql.execute("CALL sp_ShareNoteWithValidation(620001::bigint,610004::bigint,'sharing2@example.invalid','READ')"))
            .hasMessageContaining("You do not have permission to share this note.");
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM note_shares WHERE note_id=620001 AND receiver_id=610002",Integer.class)).isEqualTo(1);
        assertThatThrownBy(() -> sql.execute("CALL sp_ShareNoteWithValidation(620001::bigint,610001::bigint,repeat('x',256),'READ')"))
            .hasMessageContaining("value too long for type character varying(255)");
    }

    @Test
    void databaseRejectsSelfShareOnInsertAndUpdateAtomically() {
        assertThatThrownBy(() -> sql.execute("INSERT INTO note_shares(note_id,sender_id,receiver_id) VALUES(620001,610001,610001)"))
            .hasMessageContaining("Cannot share notes with yourself.");
        assertThatThrownBy(() -> sql.update("UPDATE note_shares SET receiver_id=sender_id WHERE id=640001"))
            .hasMessageContaining("Cannot share notes with yourself.");
        assertThat(sql.queryForObject("SELECT receiver_id FROM note_shares WHERE id=640001",Long.class)).isEqualTo(610002L);
        assertThatThrownBy(() -> sql.execute("CALL sp_ShareNoteWithValidation(620001::bigint,610001::bigint,'sharing1@example.invalid','READ')"))
            .hasMessageContaining("Cannot share notes with yourself.");
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM note_shares WHERE note_id=620001",Integer.class)).isEqualTo(1);
    }

    @Test
    void shareTimestampTracksChangesAndHonorsExplicitAssignments() {
        sql.update("UPDATE note_shares SET permission=permission WHERE id=640001");
        assertThat(sql.queryForObject("SELECT updated_at FROM note_shares WHERE id=640001",java.sql.Timestamp.class))
            .isEqualTo(java.sql.Timestamp.valueOf("2026-01-01 00:00:00"));
        sql.update("UPDATE note_shares SET permission='EDIT' WHERE id=640001");
        assertThat(sql.queryForObject("SELECT updated_at > TIMESTAMP '2026-01-01' FROM note_shares WHERE id=640001",Boolean.class)).isTrue();
        sql.update("UPDATE note_shares SET updated_at=TIMESTAMP '2026-01-01',permission='READ' WHERE id=640001");
        sql.update("UPDATE note_shares SET updated_at=updated_at,permission='EDIT' WHERE id=640001");
        assertThat(sql.queryForObject("SELECT updated_at FROM note_shares WHERE id=640001",java.sql.Timestamp.class))
            .isEqualTo(java.sql.Timestamp.valueOf("2026-01-01 00:00:00"));
        sql.update("INSERT INTO note_shares(id,note_id,sender_id,receiver_id,permission,updated_at) VALUES(640002,620001,610001,610003,'READ',TIMESTAMP '2026-01-01')");
        sql.update("UPDATE note_shares SET updated_at=updated_at,permission='READ' WHERE note_id=620001");
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM note_shares WHERE updated_at=TIMESTAMP '2026-01-01' AND note_id=620001",Integer.class)).isEqualTo(2);
        assertThatThrownBy(() -> sql.update("UPDATE note_shares SET updated_at=updated_at,receiver_id=sender_id WHERE id=640001"))
            .hasMessageContaining("Cannot share notes with yourself.");
        sql.update("UPDATE note_shares SET permission='EDIT' WHERE note_id=620001");
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM note_shares WHERE updated_at>TIMESTAMP '2026-01-01' AND note_id=620001",Integer.class)).isEqualTo(2);
        sql.update("UPDATE note_shares SET updated_at=TIMESTAMP '2026-01-01',permission='READ' WHERE note_id=620001");
        sql.execute("CREATE FUNCTION fixture_nested_share() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN IF NEW.id=640001 AND pg_trigger_depth()=1 THEN UPDATE note_shares SET permission='EDIT' WHERE id=640002; END IF; RETURN NEW; END $$");
        sql.execute("CREATE TRIGGER zz10_fixture_nested BEFORE UPDATE ON note_shares FOR EACH ROW EXECUTE FUNCTION fixture_nested_share()");
        try {
            sql.update("UPDATE note_shares SET updated_at=updated_at,permission='EDIT' WHERE id=640001");
            assertThat(sql.queryForObject("SELECT updated_at=TIMESTAMP '2026-01-01' FROM note_shares WHERE id=640001",Boolean.class)).isTrue();
            assertThat(sql.queryForObject("SELECT updated_at>TIMESTAMP '2026-01-01' FROM note_shares WHERE id=640002",Boolean.class)).isTrue();
            sql.execute("CREATE OR REPLACE FUNCTION fixture_nested_share() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN IF NEW.receiver_id=610004 THEN RAISE EXCEPTION 'fixture rollback'; END IF; RETURN NEW; END $$");
            new org.springframework.transaction.support.TransactionTemplate(
                new org.springframework.jdbc.datasource.DataSourceTransactionManager(sql.getDataSource())).executeWithoutResult(tx -> {
                    Object savepoint=tx.createSavepoint();
                    assertThatThrownBy(() -> sql.update("UPDATE note_shares SET updated_at=updated_at,receiver_id=610004 WHERE id=640001"))
                        .hasMessageContaining("fixture rollback");
                    tx.rollbackToSavepoint(savepoint);
                    sql.update("UPDATE note_shares SET permission='READ' WHERE id=640001");
                    assertThat(sql.queryForObject("SELECT updated_at>TIMESTAMP '2026-01-01' FROM note_shares WHERE id=640001",Boolean.class)).isTrue();
                });
        } finally {
            sql.execute("DROP TRIGGER zz10_fixture_nested ON note_shares");
            sql.execute("DROP FUNCTION fixture_nested_share()");
        }
        sql.update("UPDATE note_shares SET permission='EDIT' WHERE id=640001");
        assertThat(sql.queryForObject("SELECT updated_at>TIMESTAMP '2026-01-01' FROM note_shares WHERE id=640001",Boolean.class)).isTrue();
    }

    private String login(int account) throws Exception {
        String body=api.perform(post("/api/v1/auth/login").contentType("application/json")
            .content("{\"email\":\"sharing"+account+"@example.invalid\",\"password\":\"password\"}"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer "+json.readTree(body).path("data").path("token").asText();
    }

    @Test
    void apiPreservesOwnerReaderEditorAndOutsiderPermissions() throws Exception {
        String owner=login(1), reader=login(2), editor=login(3), outsider=login(4);
        api.perform(get("/api/v1/notes/620001").header("Authorization",reader)).andExpect(status().isOk());
        api.perform(get("/api/v1/notes/620001").header("Authorization",outsider)).andExpect(status().isForbidden());
        api.perform(put("/api/v1/notes/620001").header("Authorization",reader).contentType("application/json")
            .content("{\"title\":\"Denied\",\"version\":1}")).andExpect(status().isForbidden());
        api.perform(post("/api/v1/notes/620001/share").header("Authorization",outsider).contentType("application/json")
            .content("{\"email\":\"sharing3@example.invalid\",\"permission\":\"EDIT\"}")).andExpect(status().isForbidden());
        api.perform(post("/api/v1/notes/620001/share").header("Authorization",owner).contentType("application/json")
            .content("{\"email\":\"sharing1@example.invalid\",\"permission\":\"EDIT\"}")).andExpect(status().isUnprocessableEntity());
        api.perform(post("/api/v1/notes/620001/share").header("Authorization",owner).contentType("application/json")
            .content("{\"email\":\"SHARING3@example.invalid\",\"permission\":\"EDIT\"}"))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.data.permission").value("EDIT"));
        api.perform(put("/api/v1/notes/620001").header("Authorization",editor).contentType("application/json")
            .content("{\"title\":\"Editor changed\",\"version\":1}")).andExpect(status().isOk());
        api.perform(get("/api/v1/notes/620001").header("Authorization",owner))
            .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Editor changed"));
        api.perform(put("/api/v1/notes/620001/shares/640001").header("Authorization",owner).contentType("application/json")
            .content("{\"permission\":\"EDIT\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.data.permission").value("EDIT"));
        api.perform(delete("/api/v1/notes/620001/shares/640001").header("Authorization",owner)).andExpect(status().isOk());
        api.perform(get("/api/v1/notes/620001").header("Authorization",reader)).andExpect(status().isForbidden());
        api.perform(post("/api/v1/notes/620001/share").header("Authorization",owner).contentType("application/json")
            .content("{\"email\":\"sharing2@example.invalid\",\"permission\":\"READ\"}"))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.data.id").value(640001))
            .andExpect(jsonPath("$.data.permission").value("READ"));
        api.perform(get("/api/v1/notes/shared-with-me").header("Authorization",reader))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].permission").value("READ"));
    }
}
