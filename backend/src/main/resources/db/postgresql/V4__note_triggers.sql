CREATE FUNCTION notes_before_update() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.is_protected AND (NEW.password IS NULL OR char_length(trim(NEW.password)) = 0) THEN
        RAISE EXCEPTION USING ERRCODE = '45000', MESSAGE = 'Cannot lock note without password.';
    END IF;
    IF NOT NEW.is_protected AND NEW.password IS NOT NULL THEN
        NEW.password := NULL;
    END IF;
    NEW.updated_at := date_trunc('second', statement_timestamp() AT TIME ZONE 'UTC');
    IF NOT OLD.is_pinned AND NEW.is_pinned THEN
        NEW.pinned_at := NEW.updated_at;
    ELSIF OLD.is_pinned AND NOT NEW.is_pinned THEN
        NEW.pinned_at := NULL;
    END IF;
    IF NOT mysql_unicode_eq(NEW.title, OLD.title)
       OR NOT mysql_unicode_eq(coalesce(NEW.content, ''), coalesce(OLD.content, '')) THEN
        NEW.version := coalesce(OLD.version, 0) + 1;
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER tr_Notes_BeforeUpdate BEFORE UPDATE ON notes
FOR EACH ROW EXECUTE FUNCTION notes_before_update();
