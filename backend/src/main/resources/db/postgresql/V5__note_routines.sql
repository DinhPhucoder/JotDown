ALTER TABLE notes
    ALTER COLUMN created_at SET DEFAULT date_trunc('second', statement_timestamp() AT TIME ZONE 'UTC'),
    ALTER COLUMN updated_at SET DEFAULT date_trunc('second', statement_timestamp() AT TIME ZONE 'UTC');

CREATE FUNCTION notes_after_delete_clean() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    UPDATE note_shares SET deleted_at = date_trunc('second', statement_timestamp() AT TIME ZONE 'UTC')
    WHERE note_id = OLD.id AND deleted_at IS NULL;
    UPDATE note_attachments SET deleted_at = date_trunc('second', statement_timestamp() AT TIME ZONE 'UTC')
    WHERE note_id = OLD.id AND deleted_at IS NULL;
    RETURN OLD;
END;
$$;
CREATE TRIGGER tr_AfterNoteDelete_Clean AFTER DELETE ON notes
FOR EACH ROW EXECUTE FUNCTION notes_after_delete_clean();

CREATE FUNCTION fn_IsNoteProtected(p_note_id bigint) RETURNS smallint
LANGUAGE plpgsql STABLE AS $$
BEGIN
    IF p_note_id < 0 THEN RAISE EXCEPTION 'Routine argument outside source range' USING ERRCODE='22003'; END IF;
    RETURN coalesce((SELECT is_protected::integer::smallint FROM notes WHERE id=p_note_id),0::smallint);
END;
$$;

CREATE FUNCTION sp_ManageNotes_Init(p_user_id bigint) RETURNS TABLE(note_id bigint)
LANGUAGE plpgsql VOLATILE AS $$
BEGIN
    IF p_user_id < 0 THEN RAISE EXCEPTION 'Routine argument outside source range' USING ERRCODE='22003'; END IF;
    RETURN QUERY INSERT INTO notes(user_id,title,content,color) VALUES(p_user_id,'','','#ffffff') RETURNING id;
END;
$$;

CREATE FUNCTION sp_ManageNotes_GetHome(p_user_id bigint) RETURNS SETOF notes
LANGUAGE plpgsql STABLE AS $$
BEGIN
    IF p_user_id < 0 THEN RAISE EXCEPTION 'Routine argument outside source range' USING ERRCODE='22003'; END IF;
    RETURN QUERY SELECT * FROM notes WHERE user_id=p_user_id AND deleted_at IS NULL
    ORDER BY is_pinned DESC, pinned_at DESC NULLS LAST, updated_at DESC;
END;
$$;

CREATE PROCEDURE sp_ManageNotes_AutoSave(p_note_id bigint,p_title varchar(255),p_content text)
LANGUAGE plpgsql AS $$
DECLARE
    v_title varchar(255) := p_title;
BEGIN
    IF p_note_id < 0 THEN RAISE EXCEPTION 'Routine argument outside source range' USING ERRCODE='22003'; END IF;
    IF octet_length(p_content) > 65535 THEN
        RAISE EXCEPTION USING ERRCODE='22001', MESSAGE='Data too long for p_content';
    END IF;
    UPDATE notes SET title=v_title,content=p_content WHERE id=p_note_id AND deleted_at IS NULL;
END;
$$;

CREATE PROCEDURE sp_ManageNotes_Delete(p_note_id bigint)
LANGUAGE plpgsql AS $$
BEGIN
    IF p_note_id < 0 THEN RAISE EXCEPTION 'Routine argument outside source range' USING ERRCODE='22003'; END IF;
    UPDATE notes SET deleted_at=date_trunc('second',statement_timestamp() AT TIME ZONE 'UTC')
    WHERE id=p_note_id AND deleted_at IS NULL;
END;
$$;

CREATE PROCEDURE sp_ChangeNotePassword(p_note_id bigint,p_new_password varchar(255))
LANGUAGE plpgsql AS $$
DECLARE v_password varchar(255) := p_new_password;
BEGIN
    IF p_note_id < 0 THEN RAISE EXCEPTION 'Routine argument outside source range' USING ERRCODE='22003'; END IF;
    UPDATE notes SET password=v_password WHERE id=p_note_id AND deleted_at IS NULL;
END;
$$;

CREATE PROCEDURE sp_RemoveNotePassword(p_note_id bigint)
LANGUAGE plpgsql AS $$
BEGIN
    IF p_note_id < 0 THEN RAISE EXCEPTION 'Routine argument outside source range' USING ERRCODE='22003'; END IF;
    UPDATE notes SET password=NULL,is_protected=false WHERE id=p_note_id AND deleted_at IS NULL;
END;
$$;

CREATE PROCEDURE sp_SetNotePassword(p_note_id bigint,p_password varchar(255))
LANGUAGE plpgsql AS $$
DECLARE v_password varchar(255) := p_password;
BEGIN
    IF p_note_id < 0 THEN RAISE EXCEPTION 'Routine argument outside source range' USING ERRCODE='22003'; END IF;
    UPDATE notes SET password=v_password,is_protected=true WHERE id=p_note_id AND deleted_at IS NULL;
END;
$$;

CREATE PROCEDURE sp_Organize_TogglePin(p_note_id bigint)
LANGUAGE plpgsql AS $$
BEGIN
    IF p_note_id < 0 THEN RAISE EXCEPTION 'Routine argument outside source range' USING ERRCODE='22003'; END IF;
    UPDATE notes SET is_pinned=NOT is_pinned WHERE id=p_note_id AND deleted_at IS NULL;
END;
$$;

CREATE PROCEDURE sp_UI_UpdateNoteColor(p_note_id bigint,p_color varchar(7))
LANGUAGE plpgsql AS $$
DECLARE v_color varchar(7) := p_color;
BEGIN
    IF p_note_id < 0 THEN RAISE EXCEPTION 'Routine argument outside source range' USING ERRCODE='22003'; END IF;
    UPDATE notes SET color=v_color WHERE id=p_note_id AND deleted_at IS NULL;
END;
$$;

CREATE FUNCTION sp_Organize_Search(p_user_id bigint,p_keyword varchar(255)) RETURNS SETOF notes
LANGUAGE plpgsql STABLE AS $$
DECLARE v_keyword varchar(255) := p_keyword;
BEGIN
    IF p_user_id < 0 THEN RAISE EXCEPTION 'Routine argument outside source range' USING ERRCODE='22003'; END IF;
    RETURN QUERY SELECT * FROM notes
    WHERE user_id=p_user_id AND deleted_at IS NULL
      AND (title COLLATE mysql_unicode_ci LIKE ('%' || v_keyword || '%') COLLATE mysql_unicode_ci
        OR content COLLATE mysql_unicode_ci LIKE ('%' || v_keyword || '%') COLLATE mysql_unicode_ci)
    ORDER BY is_pinned DESC, updated_at DESC;
END;
$$;
