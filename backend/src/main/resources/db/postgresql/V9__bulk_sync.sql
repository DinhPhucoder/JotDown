CREATE PROCEDURE sp_BulkSyncQueue(p_user_id bigint,p_payload json)
LANGUAGE plpgsql AS $$
DECLARE
    v_item json;
    v_action varchar(10);
    v_entity_text text;
    v_entity_id bigint;
    v_title varchar(255);
    v_content text;
    v_queue_id bigint;
BEGIN
    IF p_user_id < 0 THEN RAISE EXCEPTION 'Routine argument outside source range' USING ERRCODE='22003'; END IF;
    IF p_payload IS NULL THEN RETURN; END IF;
    IF json_typeof(p_payload) <> 'array' THEN
        RAISE EXCEPTION 'Invalid action in sync payload.' USING ERRCODE='45000';
    END IF;
    FOR v_item IN SELECT value FROM json_array_elements(p_payload) LOOP
        v_action := upper(CASE WHEN json_typeof(v_item->'action')='null' THEN 'null' ELSE v_item->>'action' END);
        v_entity_text := CASE WHEN json_typeof(v_item->'entity_id')='null' THEN 'null' ELSE v_item->>'entity_id' END;
        IF v_entity_text IS NOT NULL AND v_entity_text !~ '^ *[+]?[0-9]+ *$' THEN
            RAISE EXCEPTION 'Invalid entity_id in sync payload' USING ERRCODE='22007';
        END IF;
        v_entity_id := v_entity_text::bigint;
        v_title := CASE WHEN json_typeof(v_item->'data'->'title')='null' THEN 'null'
            WHEN json_typeof(v_item->'data'->'title') IN ('object','array') THEN (v_item->'data'->'title')::jsonb::text
            ELSE v_item->'data'->>'title' END;
        v_content := CASE WHEN json_typeof(v_item->'data'->'content')='null' THEN 'null'
            WHEN json_typeof(v_item->'data'->'content') IN ('object','array') THEN (v_item->'data'->'content')::jsonb::text
            ELSE v_item->'data'->>'content' END;
        IF octet_length(v_content)>65535 THEN
            RAISE EXCEPTION 'Data too long for v_content' USING ERRCODE='22001';
        END IF;
        CASE
            WHEN mysql_unicode_eq(v_action,'CREATE') THEN
                INSERT INTO notes(user_id,title,content) VALUES(p_user_id,v_title,v_content);
            WHEN mysql_unicode_eq(v_action,'UPDATE') THEN
                UPDATE notes SET title=coalesce(v_title,title),content=coalesce(v_content,content)
                WHERE id=v_entity_id AND user_id=p_user_id AND deleted_at IS NULL;
            WHEN mysql_unicode_eq(v_action,'DELETE') THEN
                UPDATE notes SET deleted_at=date_trunc('second',statement_timestamp() AT TIME ZONE 'UTC')
                WHERE id=v_entity_id AND user_id=p_user_id AND deleted_at IS NULL;
            ELSE
                RAISE EXCEPTION 'Invalid action in sync payload.' USING ERRCODE='45000';
        END CASE;
        SELECT id INTO v_queue_id FROM sync_queue
        WHERE user_id=p_user_id AND mysql_unicode_eq(action,v_action) AND entity_id=coalesce(v_entity_id,0)
        ORDER BY id LIMIT 1;
        IF v_queue_id IS NOT NULL THEN DELETE FROM sync_queue WHERE id=v_queue_id; END IF;
    END LOOP;
END;
$$;
