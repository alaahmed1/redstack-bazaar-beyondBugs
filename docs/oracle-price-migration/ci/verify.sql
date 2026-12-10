-- CI only: checks the migrated column and that every original value survived.
SET SERVEROUTPUT ON
WHENEVER SQLERROR EXIT FAILURE
DECLARE
  n NUMBER;
BEGIN
  SELECT COUNT(*) INTO n FROM user_tab_columns
   WHERE table_name = 'PRODUCT' AND column_name = 'PRICE'
     AND data_precision = 19 AND data_scale = 3;
  IF n <> 1 THEN raise_application_error(-20100, 'PRICE is not NUMBER(19,3)'); END IF;

  SELECT COUNT(*) INTO n FROM product p JOIN rehearsal_expected e ON e.id = p.id
   WHERE DECODE(p.price, e.price, 1, 0) = 1;
  IF n <> 5 THEN raise_application_error(-20101, 'values changed, matching rows: ' || n); END IF;

  UPDATE product SET price = 1.255 WHERE name = 'typical';
  SELECT COUNT(*) INTO n FROM product WHERE name = 'typical' AND price = 1.255;
  IF n <> 1 THEN raise_application_error(-20102, 'third decimal was not kept'); END IF;
  ROLLBACK;
  dbms_output.put_line('MIGRATED VALUES VERIFIED');
END;
/
EXIT
