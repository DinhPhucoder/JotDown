CREATE FUNCTION sp_Organize_FilterByLabel(p_user_id bigint, p_label_id bigint)
RETURNS SETOF notes
LANGUAGE sql STABLE
AS $$
    SELECT n.*
    FROM notes n
    INNER JOIN note_labels nl ON n.id = nl.note_id
    WHERE n.user_id = p_user_id
      AND n.deleted_at IS NULL
      AND nl.label_id = p_label_id
    ORDER BY n.is_pinned DESC, n.updated_at DESC
$$;
