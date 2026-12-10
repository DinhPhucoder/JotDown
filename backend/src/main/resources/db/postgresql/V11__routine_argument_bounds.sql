-- PostgreSQL routine parameter typmods do not enforce the source character bounds.
CREATE OR REPLACE FUNCTION fn_CheckUserExists(p_email varchar(255)) RETURNS smallint
LANGUAGE plpgsql STABLE AS $$
DECLARE
    v_email varchar(255);
BEGIN
    v_email := p_email;
    RETURN CASE WHEN EXISTS (SELECT 1 FROM users WHERE mysql_unicode_eq(email,v_email)) THEN 1::smallint ELSE 0::smallint END;
END;
$$;

CREATE OR REPLACE FUNCTION fn_IsEmailVerified(p_email varchar(255)) RETURNS smallint
LANGUAGE plpgsql STABLE AS $$
DECLARE
    v_email varchar(255);
BEGIN
    v_email := p_email;
    RETURN CASE WHEN EXISTS (SELECT 1 FROM users WHERE mysql_unicode_eq(email,v_email) AND email_verified_at IS NOT NULL) THEN 1::smallint ELSE 0::smallint END;
END;
$$;

CREATE OR REPLACE PROCEDURE sp_ChangeUserPassword(p_user_id bigint, p_new_password varchar(255))
LANGUAGE plpgsql AS $$
DECLARE
    v_new_password varchar(255);
BEGIN
    IF p_user_id<0 THEN RAISE EXCEPTION 'Routine argument outside source range' USING ERRCODE='22003'; END IF;
    v_new_password := p_new_password;
    UPDATE users SET password=v_new_password WHERE id=p_user_id;
END;
$$;

CREATE OR REPLACE FUNCTION sp_Organize_FilterByLabel(p_user_id bigint, p_label_id bigint)
RETURNS SETOF notes
LANGUAGE plpgsql STABLE AS $$
BEGIN
    IF p_user_id<0 OR p_label_id<0 THEN RAISE EXCEPTION 'Routine argument outside source range' USING ERRCODE='22003'; END IF;
    RETURN QUERY
    SELECT n.*
    FROM notes n
    INNER JOIN note_labels nl ON n.id = nl.note_id
    WHERE n.user_id = p_user_id
      AND n.deleted_at IS NULL
      AND nl.label_id = p_label_id
    ORDER BY n.is_pinned DESC, n.updated_at DESC;
END;
$$;
