CREATE FUNCTION sp_GetRecipientSharedNotes(p_receiver_id bigint)
RETURNS TABLE(note_id bigint,title varchar(255),content text,shared_by_name varchar(255),shared_by_email varchar(255),permission varchar(255),shared_at timestamp)
LANGUAGE plpgsql STABLE AS $$
BEGIN
    IF p_receiver_id < 0 THEN RAISE EXCEPTION 'Routine argument outside source range' USING ERRCODE='22003'; END IF;
    RETURN QUERY
        SELECT n.id,n.title,n.content,u.name,u.email,ns.permission,ns.created_at
        FROM note_shares ns JOIN notes n ON ns.note_id=n.id JOIN users u ON ns.sender_id=u.id
        WHERE ns.receiver_id=p_receiver_id AND ns.deleted_at IS NULL AND n.deleted_at IS NULL
        ORDER BY ns.created_at DESC;
END;
$$;

CREATE FUNCTION prevent_self_sharing() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.sender_id=NEW.receiver_id THEN
        RAISE EXCEPTION 'Cannot share notes with yourself.' USING ERRCODE='45000';
    END IF;
    RETURN NEW;
END;
$$;
CREATE TRIGGER tr_PreventSelfSharing BEFORE INSERT ON note_shares
FOR EACH ROW EXECUTE FUNCTION prevent_self_sharing();

-- UPDATE OF distinguishes an explicit assignment, even updated_at=updated_at.
-- Depth/id tokens survive nested writes and are consumed per row; SET LOCAL rolls back on errors.
CREATE FUNCTION share_explicit_timestamp() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    PERFORM set_config('jotdown.share_explicit_timestamp',
        coalesce(current_setting('jotdown.share_explicit_timestamp',true),'')
            || '|' || pg_trigger_depth() || ':' || NEW.id || '|',true);
    RETURN NEW;
END;
$$;
CREATE FUNCTION share_update_timestamp() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    v_flags text := coalesce(current_setting('jotdown.share_explicit_timestamp',true),'');
    v_token text := '|' || pg_trigger_depth() || ':' || NEW.id || '|';
BEGIN
    IF strpos(v_flags,v_token)>0 THEN
        PERFORM set_config('jotdown.share_explicit_timestamp',replace(v_flags,v_token,''),true);
    ELSIF ROW(NEW.id,NEW.note_id,NEW.sender_id,NEW.receiver_id,NEW.permission,NEW.created_at,NEW.deleted_at)
        IS DISTINCT FROM ROW(OLD.id,OLD.note_id,OLD.sender_id,OLD.receiver_id,OLD.permission,OLD.created_at,OLD.deleted_at) THEN
        NEW.updated_at := date_trunc('second',statement_timestamp() AT TIME ZONE 'UTC');
    END IF;
    RETURN NEW;
END;
$$;
CREATE TRIGGER zz00_share_explicit_timestamp BEFORE UPDATE OF updated_at ON note_shares
FOR EACH ROW EXECUTE FUNCTION share_explicit_timestamp();
CREATE TRIGGER zz20_share_update_timestamp BEFORE UPDATE ON note_shares
FOR EACH ROW EXECUTE FUNCTION share_update_timestamp();
ALTER TABLE note_shares ALTER COLUMN created_at SET DEFAULT date_trunc('second',statement_timestamp() AT TIME ZONE 'UTC');
ALTER TABLE note_shares ALTER COLUMN updated_at SET DEFAULT date_trunc('second',statement_timestamp() AT TIME ZONE 'UTC');
CREATE TRIGGER tr_PreventSelfSharing_Update BEFORE UPDATE ON note_shares
FOR EACH ROW EXECUTE FUNCTION prevent_self_sharing();

CREATE PROCEDURE sp_RevokeAllShares(p_note_id bigint,p_owner_id bigint)
LANGUAGE plpgsql AS $$
BEGIN
    IF p_note_id < 0 OR p_owner_id < 0 THEN RAISE EXCEPTION 'Routine argument outside source range' USING ERRCODE='22003'; END IF;
    IF NOT EXISTS (SELECT 1 FROM notes WHERE id=p_note_id AND user_id=p_owner_id AND deleted_at IS NULL) THEN
        RAISE EXCEPTION 'You do not have permission to perform this action.' USING ERRCODE='45000';
    END IF;
    UPDATE note_shares SET deleted_at=date_trunc('second',statement_timestamp() AT TIME ZONE 'UTC')
    WHERE note_id=p_note_id AND deleted_at IS NULL;
END;
$$;

CREATE PROCEDURE sp_ShareNoteWithValidation(p_note_id bigint,p_sender_id bigint,p_receiver_email varchar(255),p_permission varchar(255))
LANGUAGE plpgsql AS $$
DECLARE
    v_receiver_id bigint;
    v_existing_id bigint;
    v_note_owner_id bigint;
    v_permission varchar(255);
BEGIN
    IF p_note_id < 0 OR p_sender_id < 0 THEN RAISE EXCEPTION 'Routine argument outside source range' USING ERRCODE='22003'; END IF;
    v_permission := CASE upper(rtrim(p_permission,' ')) COLLATE "C"
        WHEN 'READ' THEN 'READ' WHEN '1' THEN 'READ'
        WHEN 'EDIT' THEN 'EDIT' WHEN '2' THEN 'EDIT' END;
    IF p_permission IS NOT NULL AND v_permission IS NULL THEN
        RAISE EXCEPTION 'Data truncated for column p_permission' USING ERRCODE='22001';
    END IF;
    SELECT id INTO v_receiver_id FROM users WHERE mysql_unicode_eq(email,p_receiver_email) LIMIT 1;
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
