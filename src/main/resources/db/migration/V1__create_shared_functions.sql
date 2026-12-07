CREATE FUNCTION set_updated_at() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    NEW.updated_at := now();
    RETURN NEW;
END;
$$;

CREATE FUNCTION reject_mutation() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION '% is append-only', TG_TABLE_NAME USING ERRCODE = 'restrict_violation';
END;
$$;

CREATE FUNCTION normalize_place_key(name text) RETURNS text
LANGUAGE sql IMMUTABLE STRICT PARALLEL SAFE AS $$
    SELECT regexp_replace(lower(name), '[^a-z]', '', 'g');
$$;

CREATE FUNCTION parse_whole_number(raw text) RETURNS bigint
LANGUAGE plpgsql IMMUTABLE STRICT AS $$
DECLARE
    parsed numeric := raw::numeric;
BEGIN
    IF parsed <> trunc(parsed) THEN
        RAISE EXCEPTION 'Expected a whole number but found %', raw;
    END IF;
    RETURN parsed::bigint;
END;
$$;
