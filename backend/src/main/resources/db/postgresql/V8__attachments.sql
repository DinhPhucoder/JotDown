CREATE FUNCTION attachment_kind_enum() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF mysql_unicode_eq(NEW.attachment_kind,'IMAGE') OR rtrim(NEW.attachment_kind,' ')='1' THEN
        NEW.attachment_kind := 'IMAGE';
    ELSIF mysql_unicode_eq(NEW.attachment_kind,'FILE') OR rtrim(NEW.attachment_kind,' ')='2' THEN
        NEW.attachment_kind := 'FILE';
    END IF;
    RETURN NEW;
END;
$$;
CREATE TRIGGER attachment_kind_enum BEFORE INSERT OR UPDATE ON note_attachments
FOR EACH ROW EXECUTE FUNCTION attachment_kind_enum();

-- UPDATE OF distinguishes an explicit assignment, even updated_at=updated_at.
-- Depth/id tokens survive nested writes and are consumed per row; SET LOCAL rolls back on errors.
CREATE FUNCTION attachment_explicit_timestamp() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    PERFORM set_config('jotdown.attachment_explicit_timestamp',
        coalesce(current_setting('jotdown.attachment_explicit_timestamp',true),'')
            || '|' || pg_trigger_depth() || ':' || NEW.id || '|',true);
    RETURN NEW;
END;
$$;
CREATE FUNCTION attachment_update_timestamp() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    v_flags text := coalesce(current_setting('jotdown.attachment_explicit_timestamp',true),'');
    v_token text := '|' || pg_trigger_depth() || ':' || NEW.id || '|';
BEGIN
    IF strpos(v_flags,v_token)>0 THEN
        PERFORM set_config('jotdown.attachment_explicit_timestamp',replace(v_flags,v_token,''),true);
    ELSIF ROW(NEW.id,NEW.note_id,NEW.file_url,NEW.attachment_kind,NEW.original_name,NEW.file_type,NEW.file_size,NEW.created_at,NEW.deleted_at)
        IS DISTINCT FROM ROW(OLD.id,OLD.note_id,OLD.file_url,OLD.attachment_kind,OLD.original_name,OLD.file_type,OLD.file_size,OLD.created_at,OLD.deleted_at) THEN
        NEW.updated_at := date_trunc('second',statement_timestamp() AT TIME ZONE 'UTC');
    END IF;
    RETURN NEW;
END;
$$;
CREATE TRIGGER zz00_attachment_explicit_timestamp BEFORE UPDATE OF updated_at ON note_attachments
FOR EACH ROW EXECUTE FUNCTION attachment_explicit_timestamp();
CREATE TRIGGER zz20_attachment_update_timestamp BEFORE UPDATE ON note_attachments
FOR EACH ROW EXECUTE FUNCTION attachment_update_timestamp();
ALTER TABLE note_attachments ALTER COLUMN created_at SET DEFAULT date_trunc('second',statement_timestamp() AT TIME ZONE 'UTC');
ALTER TABLE note_attachments ALTER COLUMN updated_at SET DEFAULT date_trunc('second',statement_timestamp() AT TIME ZONE 'UTC');
