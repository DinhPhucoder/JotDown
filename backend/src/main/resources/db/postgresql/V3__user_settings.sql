CREATE FUNCTION mysql_json_set_steps(doc jsonb, steps text[], array_steps boolean[], value jsonb)
RETURNS jsonb LANGUAGE plpgsql IMMUTABLE AS $$
DECLARE
    key text := steps[1];
    index_value integer;
    child jsonb;
BEGIN
    IF cardinality(steps)=0 THEN RETURN value; END IF;
    IF array_steps[1] THEN
        IF key LIKE 'last%' THEN
            index_value := CASE WHEN jsonb_typeof(doc)='array' THEN jsonb_array_length(doc)-1 ELSE 0 END;
            IF key <> 'last' THEN index_value := index_value - substring(key from '[0-9]+$')::integer; END IF;
        ELSE index_value := key::integer;
        END IF;
        IF index_value < 0 THEN RETURN doc; END IF;
        IF jsonb_typeof(doc)<>'array' THEN
            IF index_value=0 THEN
                RETURN mysql_json_set_steps(doc,steps[2:],array_steps[2:],value);
            ELSIF cardinality(steps)=1 THEN RETURN jsonb_build_array(doc,value);
            ELSE RETURN doc;
            END IF;
        END IF;
        IF index_value >= jsonb_array_length(doc) THEN
            IF cardinality(steps)=1 THEN RETURN doc || jsonb_build_array(value); ELSE RETURN doc; END IF;
        END IF;
        key := index_value::text;
    ELSIF jsonb_typeof(doc)<>'object' THEN RETURN doc;
    END IF;
    IF cardinality(steps)=1 THEN RETURN jsonb_set(doc,ARRAY[key],value,true); END IF;
    child := CASE WHEN array_steps[1] THEN doc -> index_value ELSE doc -> key END;
    IF child IS NULL THEN RETURN doc; END IF;
    RETURN jsonb_set(doc,ARRAY[key],mysql_json_set_steps(child,steps[2:],array_steps[2:],value),false);
END;
$$;

CREATE PROCEDURE sp_UI_UpdateSettings(p_user_id bigint, p_key varchar(50), p_value varchar(100))
LANGUAGE plpgsql AS $$
DECLARE
    remaining text := p_key;
    token text;
    steps text[] := ARRAY[]::text[];
    array_steps boolean[] := ARRAY[]::boolean[];
    is_array boolean := false;
BEGIN
    IF length(p_key)>50 OR length(p_value)>100 OR p_user_id<0 THEN
        RAISE EXCEPTION 'Routine argument outside source range' USING ERRCODE='22003';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM users WHERE id=p_user_id) THEN RETURN; END IF;
    IF p_key IS NULL THEN UPDATE users SET preferences=NULL WHERE id=p_user_id; RETURN; END IF;
    LOOP
        IF is_array THEN
            token := substring(remaining from '^\[(last(?:\s*-\s*[0-9]+)?|[0-9]+)\]');
            IF token IS NULL THEN RAISE EXCEPTION 'Invalid JSON path expression' USING ERRCODE='22023'; END IF;
            remaining := substring(remaining from position(']' in remaining)+1);
            token := regexp_replace(token,'\s','','g');
        ELSE
            IF left(remaining,1)='"' THEN
                token := substring(remaining from '^("(?:[^"\\]|\\.)*")');
                IF token IS NULL THEN RAISE EXCEPTION 'Invalid JSON path expression' USING ERRCODE='22023'; END IF;
                remaining := substring(remaining from length(token)+1);
                token := token::jsonb #>> '{}';
            ELSE
                token := substring(remaining from '^([^\.\[\]]+)');
                IF token IS NULL OR token !~ '^[[:alpha:]_$][[:alnum:]_$]*$' THEN
                    RAISE EXCEPTION 'Invalid JSON path expression' USING ERRCODE='22023';
                END IF;
                remaining := substring(remaining from length(token)+1);
            END IF;
        END IF;
        steps := array_append(steps,token);
        array_steps := array_append(array_steps,is_array);
        EXIT WHEN remaining='';
        IF left(remaining,1)='.' THEN remaining := substring(remaining from 2); is_array := false;
        ELSIF left(remaining,1)='[' THEN is_array := true;
        ELSE RAISE EXCEPTION 'Invalid JSON path expression' USING ERRCODE='22023';
        END IF;
    END LOOP;
    UPDATE users SET preferences=mysql_json_set_steps(COALESCE(preferences::jsonb,'{}'::jsonb),steps,array_steps,
        COALESCE(to_jsonb(p_value),'null'::jsonb))::json WHERE id=p_user_id;
END;
$$;
