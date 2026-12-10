\set ON_ERROR_STOP on
BEGIN;
CREATE SCHEMA jotdown_collation_probe;
CREATE COLLATION jotdown_collation_probe.ignore_accent_case
    (provider = icu, locale = 'und-u-ks-level1', deterministic = false);
CREATE TEMP TABLE comparison_results ON COMMIT DROP AS
SELECT name, expected,
       left_value = right_value COLLATE jotdown_collation_probe.ignore_accent_case AS raw_icu,
       rtrim(left_value, ' ') = rtrim(right_value, ' ') COLLATE jotdown_collation_probe.ignore_accent_case AS pad_space_candidate
FROM (VALUES
    ('case', 'A', 'a', true),
    ('accent', U&'h\1ECDc', 'hoc', true),
    ('normalization', U&'\00E9', U&'e\0301', true),
    ('expansion', U&'\00DF', 'ss', true),
    ('trailing_space', 'x', 'x ', true),
    ('leading_space', ' x', 'x', false),
    ('punctuation', 'a-b', 'ab', false),
    ('distinct', 'a', 'b', false)
) AS cases(name, left_value, right_value, expected);
TABLE comparison_results;
DO $$
BEGIN
    IF EXISTS (SELECT FROM comparison_results WHERE pad_space_candidate IS DISTINCT FROM expected) THEN
        RAISE EXCEPTION 'PAD SPACE candidate differs from MySQL unicode_ci fixture';
    END IF;
END;
$$;
CREATE TABLE jotdown_collation_probe.fixture(value text NOT NULL);
CREATE UNIQUE INDEX fixture_comparison_key ON jotdown_collation_probe.fixture
    ((rtrim(value, ' ') COLLATE jotdown_collation_probe.ignore_accent_case));
INSERT INTO jotdown_collation_probe.fixture VALUES ('Original ');
DO $$
BEGIN
    BEGIN
        INSERT INTO jotdown_collation_probe.fixture VALUES ('original');
        RAISE EXCEPTION 'Expected case/trailing-space uniqueness conflict';
    EXCEPTION WHEN unique_violation THEN NULL;
    END;
    IF (SELECT value COLLATE "C" FROM jotdown_collation_probe.fixture) IS DISTINCT FROM 'Original ' COLLATE "C" THEN
        RAISE EXCEPTION 'Original stored value changed';
    END IF;
    IF (SELECT count(*) FROM jotdown_collation_probe.fixture
        WHERE rtrim(value, ' ') = rtrim('ORIGINAL', ' ') COLLATE jotdown_collation_probe.ignore_accent_case) <> 1 THEN
        RAISE EXCEPTION 'Lookup did not preserve comparison behavior';
    END IF;
END;
$$;
ROLLBACK;
DO $$
BEGIN
    IF EXISTS (SELECT FROM pg_namespace WHERE nspname = 'jotdown_collation_probe') THEN
        RAISE EXCEPTION 'Probe schema unexpectedly persisted';
    END IF;
END;
$$;
