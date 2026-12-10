-- CI only: a PRODUCT table shaped like the old one, in a throwaway database.
WHENEVER SQLERROR EXIT FAILURE
CREATE TABLE product (id RAW(16) NOT NULL PRIMARY KEY, name VARCHAR2(255 CHAR), price NUMBER(38,2));
INSERT INTO product VALUES (SYS_GUID(), 'smallest', 0.01);
INSERT INTO product VALUES (SYS_GUID(), 'typical', 12.50);
INSERT INTO product VALUES (SYS_GUID(), 'whole', 100);
INSERT INTO product VALUES (SYS_GUID(), 'large', 999999999999.99);
INSERT INTO product VALUES (SYS_GUID(), 'missing', NULL);
CREATE TABLE rehearsal_expected AS SELECT id, price FROM product;
COMMIT;
EXIT
