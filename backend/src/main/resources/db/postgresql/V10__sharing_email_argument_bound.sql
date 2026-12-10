-- Routine argument typmods are not enforced by PostgreSQL; retain the source boundary.
CREATE OR REPLACE PROCEDURE sp_ShareNoteWithValidation(p_note_id bigint,p_sender_id bigint,p_receiver_email varchar(255),p_permission varchar(255))
LANGUAGE plpgsql AS $$
DECLARE
    v_receiver_id bigint;
    v_existing_id bigint;
    v_note_owner_id bigint;
    v_permission varchar(255);
    v_receiver_email varchar(255);
BEGIN
    IF p_note_id < 0 OR p_sender_id < 0 THEN RAISE EXCEPTION 'Routine argument outside source range' USING ERRCODE='22003'; END IF;
    v_receiver_email := p_receiver_email;
    v_permission := CASE upper(rtrim(p_permission,' ')) COLLATE "C"
        WHEN 'READ' THEN 'READ' WHEN '1' THEN 'READ'
        WHEN 'EDIT' THEN 'EDIT' WHEN '2' THEN 'EDIT' END;
    IF p_permission IS NOT NULL AND v_permission IS NULL THEN
        RAISE EXCEPTION 'Data truncated for column p_permission' USING ERRCODE='22001';
    END IF;
    SELECT id INTO v_receiver_id FROM users WHERE mysql_unicode_eq(email,v_receiver_email) LIMIT 1;
    IF v_receiver_id IS NULL THEN
        RAISE EXCEPTION 'Email does not exist in the system.' USING ERRCODE='45000';
    END IF;
    SELECT user_id INTO v_note_owner_id FROM notes WHERE id=p_note_id AND deleted_at IS NULL LIMIT 1;
    IF v_note_owner_id IS NULL THEN
        RAISE EXCEPTION 'Note does not exist or has been deleted.' USING ERRCODE='45000';
    END IF;
    IF v_note_owner_id <> p_sender_id THEN
        RAISE EXCEPTION 'You do not have permission to share this note.' USING ERRCODE='45000';
    END IF;
    SELECT id INTO v_existing_id FROM note_shares
        WHERE note_id=p_note_id AND sender_id=p_sender_id AND receiver_id=v_receiver_id LIMIT 1;
    IF v_existing_id IS NOT NULL THEN
        UPDATE note_shares SET permission=v_permission,deleted_at=NULL,
            updated_at=date_trunc('second',statement_timestamp() AT TIME ZONE 'UTC') WHERE id=v_existing_id;
    ELSE
        INSERT INTO note_shares(note_id,sender_id,receiver_id,permission)
            VALUES(p_note_id,p_sender_id,v_receiver_id,v_permission);
    END IF;
END;
$$;
