-- CI only: runs rollback C from the runbook and checks the original column is back.
SET SERVEROUTPUT ON
WHENEVER SQLERROR EXIT FAILURE
ALTER TABLE product RENAME COLUMN price TO price_new;
ALTER TABLE product RENAME COLUMN price_old TO price;
DECLARE
  n NUMBER;
BEGIN
  SELECT COUNT(*) INTO n FROM user_tab_columns
   WHERE table_name = 'PRODUCT' AND column_name = 'PRICE'
     AND data_precision = 38 AND data_scale = 2;
  IF n <> 1 THEN raise_application_error(-20103, 'PRICE is not NUMBER(38,2)'); END IF;

  SELECT COUNT(*) INTO n FROM product p JOIN rehearsal_expected e ON e.id = p.id
   WHERE DECODE(p.price, e.price, 1, 0) = 1;
  IF n <> 5 THEN raise_application_error(-20104, 'values changed, matching rows: ' || n); END IF;
  dbms_output.put_line('ROLLBACK VERIFIED');
END;
/
EXIT
