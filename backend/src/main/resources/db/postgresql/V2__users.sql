CREATE FUNCTION fn_CheckUserExists(p_email varchar(255)) RETURNS smallint
LANGUAGE sql STABLE
RETURN CASE WHEN EXISTS (SELECT 1 FROM users WHERE mysql_unicode_eq(email,p_email)) THEN 1::smallint ELSE 0::smallint END;

CREATE FUNCTION fn_IsEmailVerified(p_email varchar(255)) RETURNS smallint
LANGUAGE sql STABLE
RETURN CASE WHEN EXISTS (SELECT 1 FROM users WHERE mysql_unicode_eq(email,p_email) AND email_verified_at IS NOT NULL) THEN 1::smallint ELSE 0::smallint END;

CREATE PROCEDURE sp_RegisterUser(p_name varchar(255), p_email varchar(255), p_password varchar(255))
LANGUAGE sql
BEGIN ATOMIC
    INSERT INTO users(name,email,password) VALUES(p_name,p_email,p_password);
END;

CREATE PROCEDURE sp_ChangeUserPassword(p_user_id bigint, p_new_password varchar(255))
LANGUAGE plpgsql AS $$
BEGIN
    IF p_user_id<0 THEN RAISE EXCEPTION 'Routine argument outside source range' USING ERRCODE='22003'; END IF;
    UPDATE users SET password=p_new_password WHERE id=p_user_id;
END;
$$;
