-- migrate_product_price.sql
-- Run as BAZAAR_APP with the application STOPPED, after the precheck passes.
-- Drops nothing. Every CREATE and ALTER commits immediately.
SET SERVEROUTPUT ON
SET DEFINE OFF
WHENEVER SQLERROR EXIT FAILURE ROLLBACK
WHENEVER OSERROR EXIT FAILURE ROLLBACK
ALTER SESSION SET ddl_lock_timeout = 30;

PROMPT STEP 1: guard checks (read-only)
DECLARE
  PROCEDURE require_zero(p_sql VARCHAR2, p_msg VARCHAR2) IS
    n NUMBER;
  BEGIN
    EXECUTE IMMEDIATE p_sql INTO n;
    IF n <> 0 THEN
      raise_application_error(-20000, 'ABORT, nothing changed: ' || p_msg);
    END IF;
  END;
BEGIN
  require_zero(q'[SELECT COUNT(*) FROM dual WHERE USER <> 'BAZAAR_APP'
      OR SYS_CONTEXT('USERENV','CON_NAME') <> 'FREEPDB1']',
    'connect as BAZAAR_APP to FREEPDB1');
  require_zero(q'[SELECT 1 - COUNT(*) FROM user_tab_columns
      WHERE table_name = 'PRODUCT' AND column_name = 'PRICE' AND data_type = 'NUMBER'
        AND data_precision = 38 AND data_scale = 2 AND nullable = 'Y'
        AND default_length IS NULL]',
    'PRODUCT.PRICE is not a nullable NUMBER(38,2) without a default');
  require_zero(q'[SELECT 1 - COUNT(*) FROM user_tab_columns
      WHERE table_name = 'PRODUCT' AND column_name = 'ID' AND data_type = 'RAW']',
    'PRODUCT.ID is missing or not RAW');
  require_zero(q'[SELECT COUNT(*) FROM user_tab_cols WHERE table_name = 'PRODUCT'
      AND column_name IN ('PRICE_NEW','PRICE_OLD','PRICE_V3','PRICE_RB','PRICE_APP')]',
    'a column from an earlier attempt already exists');
  require_zero(q'[SELECT COUNT(*) FROM user_objects WHERE object_name = 'PRODUCT_BAK_PRICE']',
    'PRODUCT_BAK_PRICE already exists');
  require_zero(q'[SELECT COUNT(*) FROM product WHERE ABS(price) >= 1E16]',
    'a price does not fit NUMBER(19,3)');
  require_zero(q'[SELECT COUNT(*) FROM user_ind_columns
      WHERE table_name = 'PRODUCT' AND column_name = 'PRICE']',
    'PRICE is indexed');
  require_zero(q'[SELECT COUNT(*) FROM user_ind_expressions WHERE table_name = 'PRODUCT']',
    'PRODUCT has a function-based index');
  require_zero(q'[SELECT COUNT(*) FROM user_cons_columns
      WHERE table_name = 'PRODUCT' AND column_name = 'PRICE']',
    'PRICE has a constraint');
  require_zero(q'[SELECT COUNT(*) FROM user_col_comments
      WHERE table_name = 'PRODUCT' AND column_name = 'PRICE' AND comments IS NOT NULL]',
    'PRICE has a comment');
  require_zero(q'[SELECT COUNT(*) FROM user_triggers WHERE table_name = 'PRODUCT']',
    'PRODUCT has triggers');
  dbms_output.put_line('Guard checks passed');
END;
/

PROMPT STEP 2: backup table (DDL, commits)
CREATE TABLE product_bak_price AS SELECT * FROM product;

PROMPT STEP 3: verify backup table
DECLARE
  n NUMBER;
BEGIN
  SELECT COUNT(*) INTO n
    FROM product p FULL OUTER JOIN product_bak_price b ON b.id = p.id
   WHERE p.id IS NULL OR b.id IS NULL OR DECODE(p.price, b.price, 0, 1) = 1;
  IF n <> 0 THEN
    raise_application_error(-20001, 'STOP after step 2: backup differs in ' || n || ' rows');
  END IF;
  dbms_output.put_line('Backup verified');
END;
/

PROMPT STEP 4: add new column (DDL, commits)
ALTER TABLE product ADD (price_new NUMBER(19,3));

PROMPT STEP 5: copy and verify in one transaction
LOCK TABLE product IN EXCLUSIVE MODE WAIT 30;
UPDATE product SET price_new = price;
DECLARE
  n NUMBER;
BEGIN
  SELECT COUNT(*) INTO n
    FROM product p FULL OUTER JOIN product_bak_price b ON b.id = p.id
   WHERE p.id IS NULL OR b.id IS NULL
      OR DECODE(p.price_new, p.price, 0, 1) = 1
      OR DECODE(p.price_new, b.price, 0, 1) = 1;
  IF n <> 0 THEN
    raise_application_error(-20002, 'STOP after step 4: copy differs in ' || n || ' rows');
  END IF;
  dbms_output.put_line('Copy verified');
END;
/
COMMIT;

PROMPT STEP 6: rename old column (DDL, commits)
ALTER TABLE product RENAME COLUMN price TO price_old;

PROMPT STEP 7: rename new column (DDL, commits)
ALTER TABLE product RENAME COLUMN price_new TO price;

PROMPT STEP 8: final verification
DECLARE
  n NUMBER;
BEGIN
  SELECT COUNT(*) INTO n
    FROM product p FULL OUTER JOIN product_bak_price b ON b.id = p.id
   WHERE p.id IS NULL OR b.id IS NULL
      OR DECODE(p.price, p.price_old, 0, 1) = 1
      OR DECODE(p.price, b.price, 0, 1) = 1;
  IF n <> 0 THEN
    raise_application_error(-20003, 'Renamed, but ' || n || ' rows differ. Keep the app stopped');
  END IF;
  dbms_output.put_line('MIGRATION COMPLETE');
END;
/
EXIT
