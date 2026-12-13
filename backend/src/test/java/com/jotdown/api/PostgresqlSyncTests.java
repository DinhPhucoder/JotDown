package com.jotdown.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jotdown.api.dto.response.NoteResponse;
import com.jotdown.api.service.PusherService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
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
class PostgresqlSyncTests {
    @Autowired JdbcTemplate sql;
    @Autowired MockMvc api;
    @Autowired ObjectMapper json;
    @org.springframework.test.context.bean.override.mockito.MockitoBean PusherService pusher;
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    com.jotdown.api.service.MailService mail;

    @BeforeEach
    void fixtures() {
        sql.update("DELETE FROM users WHERE id BETWEEN 810001 AND 810004");
        for (int i=1;i<=4;i++) sql.update("INSERT INTO users(id,name,email,password) VALUES(?,?,?,?)",
            810000+i,"Sync "+i,"sync"+i+"@example.invalid",
            new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(4).encode("password"));
        sql.update("INSERT INTO notes(id,user_id,title,content,version,created_at,updated_at) VALUES(820001,810001,'Before migration','Body',7,TIMESTAMP '2025-01-01',TIMESTAMP '2025-01-01')");
        sql.update("INSERT INTO note_shares(note_id,sender_id,receiver_id,permission) VALUES(820001,810001,810002,'READ'),(820001,810001,810003,'EDIT')");
    }

    private String login(int account) throws Exception {
        String result=api.perform(post("/api/v1/auth/login").contentType("application/json")
            .content("{\"email\":\"sync"+account+"@example.invalid\",\"password\":\"password\"}"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer "+json.readTree(result).path("data").path("token").asText();
    }

    private JsonNode push(String token,String changes) throws Exception {
        return json.readTree(api.perform(post("/api/v1/sync/push").header("Authorization",token)
            .contentType("application/json").content("{\"changes\":"+changes+"}"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private JsonNode note(String token) throws Exception {
        return json.readTree(api.perform(get("/api/v1/notes/820001").header("Authorization",token))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    @Test
    void offlineCreateAcknowledgesItsLocalIdWithARetrievableServerNote() throws Exception {
        String owner=login(1);
        String localId="5c9b6c49-1777-4013-abb1-48d3de2c2446";
        JsonNode result=push(owner,"[{\"action\":\"CREATE\",\"entity_id\":\""+localId+"\",\"payload\":{\"title\":\"Offline image note\",\"label_names\":[\"Offline label\"]}}]");
        assertThat(result.path("success_count").asInt()).isEqualTo(1);
        assertThat(result.path("created")).hasSize(1);
        JsonNode created=result.path("created").get(0);
        assertThat(created.path("entity_id").asText()).isEqualTo(localId);
        long serverId=created.path("server_id").asLong();
        assertThat(serverId).isPositive();
        JsonNode saved=json.readTree(api.perform(get("/api/v1/notes/"+serverId).header("Authorization",owner))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(saved.path("title").asText()).isEqualTo("Offline image note");
        assertThat(saved.path("labels").toString()).contains("Offline label");
    }

    @Test
    void failedCreateHasNoAcknowledgementAndFollowingCreateKeepsItsOwnLocalId() throws Exception {
        String owner=login(1);
        String invalidTitle="x".repeat(256);
        JsonNode result=push(owner,"[{\"action\":\"CREATE\",\"entity_id\":\"failed-local-id\",\"payload\":{\"title\":\""+invalidTitle+"\"}},{\"action\":\"CREATE\",\"entity_id\":\"committed-local-id\",\"payload\":{\"title\":\"Committed create\"}}]");
        assertThat(result.path("success_count").asInt()).isEqualTo(1);
        assertThat(result.path("failed_count").asInt()).isEqualTo(1);
        assertThat(result.path("created")).hasSize(1);
        assertThat(result.path("created").get(0).path("entity_id").asText()).isEqualTo("committed-local-id");
        long serverId=result.path("created").get(0).path("server_id").asLong();
        api.perform(get("/api/v1/notes/"+serverId).header("Authorization",owner))
            .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Committed create"));
    }

    @Test
    void realtimeUpdateContainsPersistedPinTimeAfterOfflineReplay() throws Exception {
        String owner=login(1);
        assertThat(push(owner,"[{\"action\":\"UPDATE\",\"entity_id\":820001,\"timestamp\":\"2025-01-01T00:00:00Z\",\"payload\":{\"version\":7,\"title\":\"Online\",\"is_pinned\":true}}]")
            .path("success_count").asInt()).isEqualTo(1);
        ArgumentCaptor<NoteResponse> event=ArgumentCaptor.forClass(NoteResponse.class);
        verify(pusher).broadcastNoteUpdated(event.capture(),eq("810001"));
        JsonNode persisted=note(owner);
        assertThat(event.getValue().getPinnedAt().toString()).isEqualTo(persisted.path("pinned_at").asText());
        assertThat(event.getValue().getUpdatedAt().toString()).isEqualTo(persisted.path("updated_at").asText());
        assertThat(event.getValue().getVersion()).isEqualTo(persisted.path("version").asInt());
    }

    @Test
    void bulkUpdatesOwnActiveNotesAndConsumesOnlyOldestMatchingQueueEntry() {
        sql.update("INSERT INTO sync_queue(id,user_id,action,entity_id,payload) VALUES(860001,810001,'UPDATE',820001,'{}'),(860002,810001,'UPDATE',820001,'{\"different\":true}'),(860003,810002,'UPDATE',820001,'{}')");
        sql.execute("CALL sp_BulkSyncQueue(810001,'[{\"action\":\"update\",\"entity_id\":820001,\"data\":{\"title\":\"Bulk\"}}]'::json)");
        assertThat(sql.queryForObject("SELECT title FROM notes WHERE id=820001",String.class)).isEqualTo("Bulk");
        assertThat(sql.queryForList("SELECT id FROM sync_queue WHERE id BETWEEN 860001 AND 860003 ORDER BY id",Long.class)).containsExactly(860002L,860003L);
        sql.execute("CALL sp_BulkSyncQueue(810002,'[{\"action\":\"UPDATE\",\"entity_id\":820001,\"data\":{\"title\":\"Forbidden\"}}]'::json)");
        assertThat(sql.queryForObject("SELECT title FROM notes WHERE id=820001",String.class)).isEqualTo("Bulk");
        assertThat(sql.queryForObject("SELECT count(*) FROM sync_queue WHERE id=860003",Integer.class)).isZero();
    }

    @Test
    void replayedAttachmentIsIncludedInRealtimePayload() throws Exception {
        String owner=login(1);
        assertThat(push(owner,"[{\"action\":\"ATTACHMENT_ADD\",\"entity_id\":820001,\"payload\":{\"file_url\":\"https://example.invalid/offline.png\",\"file_type\":\"png\",\"file_size\":64}}]")
            .path("success_count").asInt()).isEqualTo(1);
        ArgumentCaptor<NoteResponse> event=ArgumentCaptor.forClass(NoteResponse.class);
        verify(pusher).broadcastNoteUpdated(event.capture(),eq("810001"));
        assertThat(event.getValue().getAttachments()).hasSize(1);
        assertThat(event.getValue().getAttachments().getFirst().getId()).isEqualTo(note(owner).path("attachments").get(0).path("id").asLong());
        assertThat(event.getValue().getUpdatedAt().toString()).isEqualTo(note(owner).path("updated_at").asText());
    }

    @Test
    void failedActionRollsBackOnlyItsNoteAndLabelsWhileFollowingActionCommits() throws Exception {
        String owner=login(1);
        String invalidTitle="x".repeat(256);
        JsonNode result=push(owner,"[{\"action\":\"UPDATE\",\"entity_id\":820001,\"payload\":{\"version\":7,\"title\":\""+invalidTitle+"\",\"label_names\":[\"Rollback label\"]}},{\"action\":\"CREATE\",\"payload\":{\"title\":\"After failure\",\"label_names\":[\"Committed label\"]}}]");
        assertThat(result.path("success_count").asInt()).isEqualTo(1);
        assertThat(result.path("failed_count").asInt()).isEqualTo(1);
        assertThat(result.path("created")).isEmpty();
        assertThat(note(owner).path("title").asText()).isEqualTo("Before migration");
        assertThat(note(owner).path("version").asInt()).isEqualTo(7);
        JsonNode labels=json.readTree(api.perform(get("/api/v1/labels").header("Authorization",owner))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(labels.toString()).contains("Committed label").doesNotContain("Rollback label");
        JsonNode pulled=pull(owner,"2024-12-31T23:59:59Z");
        assertThat(pulled.path("notes").toString()).contains("After failure");
    }

    private JsonNode pull(String token,String since) throws Exception {
        return json.readTree(api.perform(get("/api/v1/sync/pull").param("since",since).header("Authorization",token))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    @Test
    void oldCursorStillPullsUpdatedAndDeletedNotesWithoutChangingConflictContract() throws Exception {
        String owner=login(1);
        assertThat(pull(owner,"2024-12-31T23:59:59Z").path("notes")).hasSize(1);
        JsonNode stale=push(owner,"[{\"action\":\"UPDATE\",\"entity_id\":820001,\"payload\":{\"version\":6,\"title\":\"Stale\"}}]");
        assertThat(stale.path("success_count").asInt()).isZero();
        assertThat(stale.path("failed_count").asInt()).isZero();
        assertThat(stale.path("created")).isEmpty();
        assertThat(stale.path("conflicts").get(0).path("reason").asText()).isEqualTo("STALE_VERSION");
        assertThat(stale.path("conflicts").get(0).path("server_note").path("version").asInt()).isEqualTo(7);
        assertThat(push(owner,"[{\"action\":\"UPDATE\",\"entity_id\":820001,\"payload\":{\"version\":7,\"title\":\"Replayed\"}}]").path("success_count").asInt()).isEqualTo(1);
        assertThat(pull(owner,"2025-01-01T00:00:00Z").path("notes").get(0).path("title").asText()).isEqualTo("Replayed");
        assertThat(push(owner,"[{\"action\":\"DELETE\",\"entity_id\":820001}]").path("success_count").asInt()).isEqualTo(1);
        JsonNode deleted=pull(owner,"2025-01-01T00:00:00Z");
        assertThat(deleted.path("notes")).isEmpty();
        assertThat(deleted.path("deleted_ids").get(0).asLong()).isEqualTo(820001L);
    }

    @Test
    void sharedReadCannotReplayButEditCanAndAttachmentRemovalIsReplayed() throws Exception {
        String reader=login(2),editor=login(3),owner=login(1);
        String update="[{\"action\":\"UPDATE\",\"entity_id\":820001,\"payload\":{\"version\":7,\"title\":\"Shared edit\"}}]";
        assertThat(push(reader,update).path("conflicts").get(0).path("reason").asText()).isEqualTo("NOTE_NOT_FOUND");
        assertThat(push(editor,update).path("success_count").asInt()).isEqualTo(1);
        assertThat(note(owner).path("title").asText()).isEqualTo("Shared edit");
        assertThat(push(editor,"[{\"action\":\"ATTACHMENT_ADD\",\"entity_id\":820001,\"payload\":{\"file_url\":\"https://example.invalid/sync.png\",\"file_type\":\"png\",\"file_size\":64}}]").path("success_count").asInt()).isEqualTo(1);
        long attachment=note(owner).path("attachments").get(0).path("id").asLong();
        assertThat(push(editor,"[{\"action\":\"ATTACHMENT_REMOVE\",\"entity_id\":820001,\"payload\":{\"attachment_id\":"+attachment+"}}]").path("success_count").asInt()).isEqualTo(1);
        assertThat(note(owner).path("attachments")).isEmpty();
    }

    @Test
    void bulkFailureRollsBackEarlierWritesAndQueueConsumption() {
        sql.update("INSERT INTO sync_queue(id,user_id,action,entity_id,payload) VALUES(860001,810001,'UPDATE',820001,'{}')");
        assertThatThrownBy(()->sql.execute("CALL sp_BulkSyncQueue(810001,'[{\"action\":\"UPDATE\",\"entity_id\":820001,\"data\":{\"title\":\"Must rollback\"}},{\"action\":\"INVALID\"}]'::json)"))
            .hasMessageContaining("Invalid action in sync payload.");
        assertThat(sql.queryForObject("SELECT title FROM notes WHERE id=820001",String.class)).isEqualTo("Before migration");
        assertThat(sql.queryForObject("SELECT version FROM notes WHERE id=820001",Integer.class)).isEqualTo(7);
        assertThat(sql.queryForObject("SELECT count(*) FROM sync_queue WHERE id=860001",Integer.class)).isEqualTo(1);
    }

    @Test
    void bulkKeepsSourceUnicodeActionAndJsonValueSemantics() {
        sql.execute("CALL sp_BulkSyncQueue(810001,'[{\"action\":\"UPDÁTE\",\"entity_id\":820001,\"data\":{\"title\":null,\"content\":{\"a\":1}}}]'::json)");
        assertThat(sql.queryForObject("SELECT title FROM notes WHERE id=820001",String.class)).isEqualTo("null");
        assertThat(sql.queryForObject("SELECT content FROM notes WHERE id=820001",String.class)).isEqualTo("{\"a\": 1}");
        sql.execute("CALL sp_BulkSyncQueue(810001,'[{\"action\":\"CREATE\",\"data\":{\"title\":\"Bulk created\",\"content\":\"Body\"}}]'::json)");
        assertThat(sql.queryForObject("SELECT count(*) FROM notes WHERE user_id=810001 AND title='Bulk created'",Integer.class)).isEqualTo(1);
        sql.execute("CALL sp_BulkSyncQueue(810001,'[{\"action\":\"DELETE\",\"entity_id\":820001}]'::json)");
        assertThat(sql.queryForObject("SELECT deleted_at IS NOT NULL FROM notes WHERE id=820001",Boolean.class)).isTrue();
        sql.execute("CALL sp_BulkSyncQueue(810001,NULL)");
        sql.execute("CALL sp_BulkSyncQueue(810001,'[]'::json)");
        assertThatThrownBy(()->sql.execute("CALL sp_BulkSyncQueue(810001,'{\"action\":\"CREATE\"}'::json)"))
            .hasMessageContaining("Invalid action in sync payload.");
        assertThatThrownBy(()->sql.execute("CALL sp_BulkSyncQueue(810001,'null'::json)"))
            .hasMessageContaining("Invalid action in sync payload.");
    }
}
