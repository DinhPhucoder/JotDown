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
    "spring.task.scheduling.enabled=false",
    "app.cloudinary.cloud-name=ticket07-fixture",
    "app.cloudinary.api-key=fixture-key",
    "app.cloudinary.api-secret=fixture-secret"
})
@ActiveProfiles("dev")
@AutoConfigureMockMvc
class PostgresqlAttachmentTests {
    @Autowired JdbcTemplate sql;
    @Autowired MockMvc api;
    @Autowired ObjectMapper json;
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    com.jotdown.api.service.PusherService pusherService;
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    com.jotdown.api.service.MailService mailService;

    @BeforeEach
    void fixtures() {
        sql.update("DELETE FROM users WHERE id BETWEEN 710001 AND 710004");
        for (int i=1; i<=4; i++) {
            sql.update("INSERT INTO users(id,name,email,password) VALUES(?,?,?,?)",710000+i,
                "Attachment "+i,"attachment"+i+"@example.invalid",
                new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(4).encode("password"));
        }
        sql.update("INSERT INTO notes(id,user_id,title,content,version) VALUES(720001,710001,'Attachment fixture','Body',1)");
        sql.update("INSERT INTO note_shares(note_id,sender_id,receiver_id,permission) VALUES(720001,710001,710002,'READ'),(720001,710001,710003,'EDIT')");
        sql.update("INSERT INTO note_attachments(id,note_id,file_url,updated_at) VALUES(750001,720001,'https://res.cloudinary.com/ticket07-fixture/image/upload/note-attachments/fixture.png',TIMESTAMP '2026-01-01')");
    }

    @Test
    void attachmentKindPreservesSourceEnumCoercionAndRejectsInvalidValues() {
        sql.update("UPDATE note_attachments SET attachment_kind='ímage ' WHERE id=750001");
        assertThat(sql.queryForObject("SELECT attachment_kind FROM note_attachments WHERE id=750001",String.class)).isEqualTo("IMAGE");
        sql.update("UPDATE note_attachments SET attachment_kind='2' WHERE id=750001");
        assertThat(sql.queryForObject("SELECT attachment_kind FROM note_attachments WHERE id=750001",String.class)).isEqualTo("FILE");
        sql.update("UPDATE note_attachments SET attachment_kind='1 ' WHERE id=750001");
        assertThat(sql.queryForObject("SELECT attachment_kind FROM note_attachments WHERE id=750001",String.class)).isEqualTo("IMAGE");
        assertThatThrownBy(() -> sql.update("UPDATE note_attachments SET attachment_kind='unknown' WHERE id=750001"))
            .isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThat(sql.queryForObject("SELECT attachment_kind FROM note_attachments WHERE id=750001",String.class)).isEqualTo("IMAGE");
        assertThatThrownBy(() -> sql.update("UPDATE note_attachments SET attachment_kind=NULL WHERE id=750001"))
            .isInstanceOf(org.springframework.dao.DataAccessException.class);
    }

    @Test
    void attachmentTimestampTracksChangesAndHonorsExplicitAssignment() {
        sql.update("UPDATE note_attachments SET original_name=original_name WHERE id=750001");
        assertThat(sql.queryForObject("SELECT updated_at FROM note_attachments WHERE id=750001",java.sql.Timestamp.class))
            .isEqualTo(java.sql.Timestamp.valueOf("2026-01-01 00:00:00"));
        sql.update("UPDATE note_attachments SET original_name='renamed.png' WHERE id=750001");
        assertThat(sql.queryForObject("SELECT updated_at > TIMESTAMP '2026-01-01' FROM note_attachments WHERE id=750001",Boolean.class)).isTrue();
        sql.update("UPDATE note_attachments SET updated_at=TIMESTAMP '2026-01-01' WHERE id=750001");
        sql.update("UPDATE note_attachments SET updated_at=updated_at,original_name='explicit.png' WHERE id=750001");
        assertThat(sql.queryForObject("SELECT updated_at FROM note_attachments WHERE id=750001",java.sql.Timestamp.class))
            .isEqualTo(java.sql.Timestamp.valueOf("2026-01-01 00:00:00"));
    }

    private String login(int account) throws Exception {
        String body=api.perform(post("/api/v1/auth/login").contentType("application/json")
            .content("{\"email\":\"attachment"+account+"@example.invalid\",\"password\":\"password\"}"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer "+json.readTree(body).path("data").path("token").asText();
    }

    @Test
    void timestampAssignmentsRemainScopedAcrossMultipleRowsNestedUpdatesAndRollback() {
        sql.update("INSERT INTO note_attachments(id,note_id,file_url,updated_at) VALUES(750002,720001,'nested fixture',TIMESTAMP '2026-01-01')");
        sql.update("UPDATE note_attachments SET updated_at=updated_at,original_name='multirow' WHERE note_id=720001");
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM note_attachments WHERE note_id=720001 AND updated_at=TIMESTAMP '2026-01-01'",Integer.class)).isEqualTo(2);
        sql.update("UPDATE note_attachments SET original_name='implicit' WHERE note_id=720001");
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM note_attachments WHERE note_id=720001 AND updated_at>TIMESTAMP '2026-01-01'",Integer.class)).isEqualTo(2);
        sql.update("UPDATE note_attachments SET updated_at=TIMESTAMP '2026-01-01' WHERE note_id=720001");
        sql.execute("CREATE FUNCTION fixture_nested_attachment() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN IF NEW.id=750001 AND pg_trigger_depth()=1 THEN UPDATE note_attachments SET original_name='nested' WHERE id=750002; END IF; RETURN NEW; END $$");
        sql.execute("CREATE TRIGGER zz10_fixture_nested BEFORE UPDATE ON note_attachments FOR EACH ROW EXECUTE FUNCTION fixture_nested_attachment()");
        try {
            sql.update("UPDATE note_attachments SET updated_at=updated_at,original_name='outer' WHERE id=750001");
            assertThat(sql.queryForObject("SELECT updated_at=TIMESTAMP '2026-01-01' FROM note_attachments WHERE id=750001",Boolean.class)).isTrue();
            assertThat(sql.queryForObject("SELECT updated_at>TIMESTAMP '2026-01-01' FROM note_attachments WHERE id=750002",Boolean.class)).isTrue();
            sql.execute("CREATE OR REPLACE FUNCTION fixture_nested_attachment() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN IF NEW.original_name='fail' THEN RAISE EXCEPTION 'fixture rollback'; END IF; RETURN NEW; END $$");
            new org.springframework.transaction.support.TransactionTemplate(
                new org.springframework.jdbc.datasource.DataSourceTransactionManager(sql.getDataSource())).executeWithoutResult(tx -> {
                    Object savepoint=tx.createSavepoint();
                    assertThatThrownBy(() -> sql.update("UPDATE note_attachments SET updated_at=updated_at,original_name='fail' WHERE id=750001"))
                        .hasMessageContaining("fixture rollback");
                    tx.rollbackToSavepoint(savepoint);
                    sql.update("UPDATE note_attachments SET original_name='after rollback' WHERE id=750001");
                    assertThat(sql.queryForObject("SELECT updated_at>TIMESTAMP '2026-01-01' FROM note_attachments WHERE id=750001",Boolean.class)).isTrue();
                });
        } finally {
            sql.execute("DROP TRIGGER zz10_fixture_nested ON note_attachments");
            sql.execute("DROP FUNCTION fixture_nested_attachment()");
        }
    }

    @Test
    void migratedMetadataRetainsBothKindsUnsignedSizeNullsAndSourceTimestamps() throws Exception {
        sql.update("UPDATE note_attachments SET attachment_kind='FILE',file_size=4294967295,original_name='Tệp nguồn.pdf',file_type='application/pdf',created_at=TIMESTAMP '2025-12-01 12:34:56',updated_at=TIMESTAMP '2025-12-02 12:34:56' WHERE id=750001");
        api.perform(get("/api/v1/notes/720001").header("Authorization",login(1)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.attachments[0].id").value(750001))
            .andExpect(jsonPath("$.attachments[0].note_id").value(720001))
            .andExpect(jsonPath("$.attachments[0].file_url").value("https://res.cloudinary.com/ticket07-fixture/image/upload/note-attachments/fixture.png"))
            .andExpect(jsonPath("$.attachments[0].attachment_kind").value("FILE"))
            .andExpect(jsonPath("$.attachments[0].file_size").value(4294967295L))
            .andExpect(jsonPath("$.attachments[0].original_name").value("Tệp nguồn.pdf"))
            .andExpect(jsonPath("$.attachments[0].file_type").value("application/pdf"))
            .andExpect(jsonPath("$.attachments[0].created_at").value("2025-12-01T12:34:56"));
        assertThat(sql.queryForObject("SELECT updated_at FROM note_attachments WHERE id=750001",java.sql.Timestamp.class))
            .isEqualTo(java.sql.Timestamp.valueOf("2025-12-02 12:34:56"));
        sql.update("UPDATE note_attachments SET attachment_kind='IMAGE',file_size=0,original_name=NULL,file_type=NULL WHERE id=750001");
        api.perform(get("/api/v1/notes/720001").header("Authorization",login(2)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.attachments[0].attachment_kind").value("IMAGE"))
            .andExpect(jsonPath("$.attachments[0].file_size").value(0))
            .andExpect(jsonPath("$.attachments[0].original_name").isEmpty())
            .andExpect(jsonPath("$.attachments[0].file_type").isEmpty());
        assertThatThrownBy(() -> sql.update("UPDATE note_attachments SET file_size=4294967296 WHERE id=750001"))
            .isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThatThrownBy(() -> sql.update("UPDATE note_attachments SET file_size=-1 WHERE id=750001"))
            .isInstanceOf(org.springframework.dao.DataAccessException.class);
        sql.update("UPDATE note_attachments SET deleted_at=TIMESTAMP '2026-01-03' WHERE id=750001");
        api.perform(get("/api/v1/notes/720001").header("Authorization",login(1)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.attachments").isEmpty());
        assertThat(sql.queryForObject("SELECT deleted_at FROM note_attachments WHERE id=750001",java.sql.Timestamp.class))
            .isEqualTo(java.sql.Timestamp.valueOf("2026-01-03 00:00:00"));
    }

    @Test
    void ownerAndEditorAddRemoveMetadataWhileReaderAndOutsiderCannotWrite() throws Exception {
        String owner=login(1), reader=login(2), editor=login(3), outsider=login(4);
        api.perform(post("/api/v1/attachments/signature").header("Authorization",owner))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.folder").value("note-attachments"))
            .andExpect(jsonPath("$.data.signature").isString());
        api.perform(post("/api/v1/notes/720001/attachments/signature").header("Authorization",editor))
            .andExpect(status().isOk());
        for (String denied : new String[]{reader,outsider}) {
            api.perform(post("/api/v1/notes/720001/attachments/signature").header("Authorization",denied))
                .andExpect(status().isForbidden());
            api.perform(post("/api/v1/notes/720001/attachments").header("Authorization",denied)
                .contentType("application/json").content(attachmentPayload()))
                .andExpect(status().isForbidden());
            api.perform(delete("/api/v1/notes/720001/attachments/750001").header("Authorization",denied))
                .andExpect(status().isForbidden());
        }
        api.perform(get("/api/v1/notes/720001").header("Authorization",outsider)).andExpect(status().isForbidden());
        for (String allowed : new String[]{owner,editor}) {
            String result=api.perform(post("/api/v1/notes/720001/attachments").header("Authorization",allowed)
                .contentType("application/json").content(attachmentPayload()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.file_size").value(64))
                .andExpect(jsonPath("$.data.file_type").value("image/png"))
                .andExpect(jsonPath("$.data.attachment_kind").value("IMAGE"))
                .andReturn().getResponse().getContentAsString();
            long id=json.readTree(result).path("data").path("id").asLong();
            api.perform(get("/api/v1/notes/720001").header("Authorization",reader))
                .andExpect(status().isOk()).andExpect(jsonPath("$.attachments.length()").value(2));
            api.perform(delete("/api/v1/notes/720001/attachments/"+id).header("Authorization",allowed))
                .andExpect(status().isOk());
            api.perform(get("/api/v1/notes/720001").header("Authorization",reader))
                .andExpect(status().isOk()).andExpect(jsonPath("$.attachments.length()").value(1));
            assertThat(sql.queryForObject("SELECT deleted_at IS NOT NULL FROM note_attachments WHERE id=?",Boolean.class,id)).isTrue();
        }
    }

    private String attachmentPayload() {
        return "{\"file_url\":\"https://res.cloudinary.com/ticket07-fixture/image/upload/note-attachments/new.png\",\"file_size\":64,\"file_type\":\"PNG\",\"original_name\":\"new.png\"}";
    }

    @Test
    void protectedNotesBlurMetadataUntilAuthorizedPasswordVerification() throws Exception {
        sql.update("UPDATE notes SET password=?,is_protected=true WHERE id=720001",
            new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(4).encode("note-secret"));
        for (int account : new int[]{1,2,3}) {
            String token=login(account);
            api.perform(get("/api/v1/notes/720001").header("Authorization",token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.attachments[0].file_url")
                    .value("https://res.cloudinary.com/ticket07-fixture/image/upload/e_blur:2000/note-attachments/fixture.png"));
            api.perform(post("/api/v1/notes/720001/verify-password").header("Authorization",token)
                .contentType("application/json").content("{\"password\":\"wrong\"}"))
                .andExpect(status().isForbidden());
            api.perform(post("/api/v1/notes/720001/verify-password").header("Authorization",token)
                .contentType("application/json").content("{\"password\":\"note-secret\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.note.attachments[0].file_url")
                    .value("https://res.cloudinary.com/ticket07-fixture/image/upload/note-attachments/fixture.png"));
        }
        api.perform(post("/api/v1/notes/720001/verify-password").header("Authorization",login(4))
            .contentType("application/json").content("{\"password\":\"note-secret\"}"))
            .andExpect(status().isForbidden());
    }
}
