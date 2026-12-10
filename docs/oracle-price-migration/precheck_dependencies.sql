-- precheck_dependencies.sql : run as SYSDBA. Changes nothing.
SET DEFINE OFF
WHENEVER SQLERROR EXIT FAILURE
WHENEVER OSERROR EXIT FAILURE
ALTER SESSION SET CONTAINER = FREEPDB1;
-- After the container switch, which discards the output buffer setting.
SET SERVEROUTPUT ON

DECLARE
  v_total NUMBER := 0;
  PROCEDURE check_zero(p_label VARCHAR2, p_sql VARCHAR2) IS
    n NUMBER;
  BEGIN
    EXECUTE IMMEDIATE p_sql INTO n;
    dbms_output.put_line(RPAD(p_label, 40) || n);
    v_total := v_total + n;
  END;
BEGIN
  check_zero('Objects depending on PRODUCT', q'[SELECT COUNT(*) FROM dba_dependencies
    WHERE referenced_owner = 'BAZAAR_APP' AND referenced_name = 'PRODUCT'
      AND referenced_type = 'TABLE' AND type <> 'SYNONYM']');
  check_zero('Objects depending via a synonym', q'[SELECT COUNT(*) FROM dba_dependencies d
    JOIN dba_synonyms s ON s.owner = d.referenced_owner AND s.synonym_name = d.referenced_name
    WHERE d.referenced_type = 'SYNONYM'
      AND s.table_owner = 'BAZAAR_APP' AND s.table_name = 'PRODUCT']');
  check_zero('Triggers on PRODUCT', q'[SELECT COUNT(*) FROM dba_triggers
    WHERE table_owner = 'BAZAAR_APP' AND table_name = 'PRODUCT']');
  check_zero('Indexes on PRICE', q'[SELECT COUNT(*) FROM dba_ind_columns
    WHERE table_owner = 'BAZAAR_APP' AND table_name = 'PRODUCT' AND column_name = 'PRICE']');
  check_zero('Function-based indexes', q'[SELECT COUNT(*) FROM dba_ind_expressions
    WHERE table_owner = 'BAZAAR_APP' AND table_name = 'PRODUCT']');
  check_zero('Foreign keys referencing PRICE', q'[SELECT COUNT(*) FROM dba_constraints f
    JOIN dba_cons_columns c ON c.owner = f.r_owner AND c.constraint_name = f.r_constraint_name
    WHERE f.constraint_type = 'R' AND c.owner = 'BAZAAR_APP'
      AND c.table_name = 'PRODUCT' AND c.column_name = 'PRICE']');
  check_zero('Column grants on PRICE', q'[SELECT COUNT(*) FROM dba_col_privs
    WHERE owner = 'BAZAAR_APP' AND table_name = 'PRODUCT' AND column_name = 'PRICE']');
  check_zero('Security policies', q'[SELECT COUNT(*) FROM dba_policies
    WHERE object_owner = 'BAZAAR_APP' AND object_name = 'PRODUCT']');
  check_zero('Materialized view logs', q'[SELECT COUNT(*) FROM dba_mview_logs
    WHERE log_owner = 'BAZAAR_APP' AND master = 'PRODUCT']');

  IF v_total <> 0 THEN
    raise_application_error(-20000, 'PRECHECK FAILED: do not migrate');
  END IF;
  dbms_output.put_line('PRECHECK PASSED');
END;
/

PROMPT For information only (a rename does not break these):
SELECT owner, synonym_name FROM dba_synonyms WHERE table_owner = 'BAZAAR_APP' AND table_name = 'PRODUCT';
SELECT grantee, privilege FROM dba_tab_privs WHERE owner = 'BAZAAR_APP' AND table_name = 'PRODUCT';
EXIT
