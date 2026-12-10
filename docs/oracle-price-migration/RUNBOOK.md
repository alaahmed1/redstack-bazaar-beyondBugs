# Product price migration: backup, rehearsal, recovery

The SQL is rehearsed in CI against a throwaway Oracle database with sample rows (`ci/`). The backup and restore commands have not been run, and nothing here has been run against real data.

**Run these only against a copy first. Run the real migration only after a clean rehearsal of the restored copy.**

## Backup, restore and rehearsal

Conceptually sound: the data lives in one named volume, and a cold file copy restored under the same image should open as the same database. This relies on the `gvenzl` image keeping its config files inside that volume, which the rehearsal must prove.

Stop the Spring Boot app first. Run these in one PowerShell window, one step at a time.

**1. Confirm volume and image**

```powershell
$c = 'redstack-bazaar-beyondbugs-db-1'
$info = (docker inspect $c | ConvertFrom-Json)[0]
$info.Mounts | Format-Table Type, Name, Destination, RW
$vol = ($info.Mounts | Where-Object { $_.Destination -eq '/opt/oracle/oradata' }).Name
$img = $info.Image
if (-not $vol) { throw 'No named volume at /opt/oracle/oradata. Stop here.' }
"volume=$vol  image=$img"
```

**2. Shut down cleanly**

```powershell
docker stop -t 180 $c
(docker inspect $c | ConvertFrom-Json)[0].State.ExitCode
docker logs --tail 20 $c
```

Exit code `137` means Oracle was killed. Start it again and retry. The log should show the database shutting down.

**3. Back up (source mounted read-only) and verify**

```powershell
New-Item -ItemType Directory -Force C:\bazaar-backups
docker run --rm --entrypoint tar -v "${vol}:/src:ro" -v C:\bazaar-backups:/dst redis:7-alpine czf /dst/oradata-before-price.tgz -C /src .
$LASTEXITCODE    # must be 0
tar -tzf C:\bazaar-backups\oradata-before-price.tgz | Select-String 'dbconfig|\.dbf'
Get-FileHash C:\bazaar-backups\oradata-before-price.tgz
```

Expect both `.dbf` files and `dbconfig` entries.

**4. Restore into a new volume**

```powershell
docker volume ls -q -f 'name=^bazaar-oracle-restored$'    # must print nothing
docker volume create bazaar-oracle-restored
docker run --rm --entrypoint tar -v bazaar-oracle-restored:/dst -v C:\bazaar-backups:/src:ro redis:7-alpine xzpf /src/oradata-before-price.tgz -C /dst
docker run -d --name bazaar-restore-test -p 127.0.0.1:1522:1521 -e ORACLE_RANDOM_PASSWORD=yes -v bazaar-oracle-restored:/opt/oracle/oradata $img
docker exec bazaar-restore-test healthcheck.sh            # repeat until exit code 0
```

**5. Rehearse on the copy**

```powershell
# from this folder
docker cp precheck_dependencies.sql bazaar-restore-test:/tmp/
docker cp migrate_product_price.sql bazaar-restore-test:/tmp/
docker exec -it bazaar-restore-test sqlplus "/ as sysdba" "@/tmp/precheck_dependencies.sql"
docker exec -it bazaar-restore-test sqlplus bazaar_app@//localhost:1521/FREEPDB1 "@/tmp/migrate_product_price.sql"
```

Your existing app password works on the copy. Confirm your real products are there. Then start the app against it:

```powershell
cd bazaar
$env:SPRING_DATASOURCE_URL='jdbc:oracle:thin:@//localhost:1522/FREEPDB1'; $env:SERVER_PORT='8081'
.\mvnw.cmd spring-boot:run
# after Ctrl+C:
Remove-Item Env:SPRING_DATASOURCE_URL
```

**6. Real migration, only after a clean rehearsal**

```powershell
docker stop -t 180 bazaar-restore-test
docker start $c
```

When it is healthy, repeat the four commands from step 5 with `$c` in place of `bazaar-restore-test`.

## Partial-failure recovery

None of these drop anything. Keep the app stopped, then see which columns exist:

```sql
SELECT column_name, data_precision, data_scale FROM user_tab_columns
WHERE table_name = 'PRODUCT' AND column_name LIKE 'PRICE%';
```

| State | Where the true values are | Action |
|---|---|---|
| Failed in step 1 | `PRICE` | Nothing changed |
| Failed in steps 2–6, `PRICE` still (38,2) | `PRICE` | A |
| `PRICE_OLD` and `PRICE_NEW`, no `PRICE` | `PRICE_OLD` | B1 or B2 |
| `PRICE_OLD`, `PRICE_NEW` **and** `PRICE` | `PRICE_OLD`, plus anything the app wrote to `PRICE` | B3 |
| Step 8 reported differences | All columns and the backup table | Change nothing; inspect the differing rows |

**A. Set leftovers aside, then retry** (run only the lines whose object exists; use `failed2` next time):

```sql
ALTER TABLE product RENAME COLUMN price_new TO price_failed1;
RENAME product_bak_price TO product_bak_price_failed1;
```

**B1. Finish forward.** The first query must return `0`.

```sql
SELECT COUNT(*) FROM product WHERE DECODE(price_new, price_old, 0, 1) = 1;
ALTER TABLE product RENAME COLUMN price_new TO price;
```

**B2. Go back:**

```sql
ALTER TABLE product RENAME COLUMN price_old TO price;
-- then run A
```

**B3. The app was started in state B,** so Hibernate added an empty `PRICE` and may have received writes:

```sql
ALTER TABLE product RENAME COLUMN price TO price_app;
ALTER TABLE product RENAME COLUMN price_new TO price;
UPDATE product SET price = price_app WHERE price_app IS NOT NULL;
COMMIT;
```

### Undoing a completed migration

**C. Lossless, only if this returns `0`:**

```sql
SELECT COUNT(*) FROM product WHERE DECODE(price, price_old, 0, 1) = 1;
ALTER TABLE product RENAME COLUMN price TO price_new;
ALTER TABLE product RENAME COLUMN price_old TO price;
```

**D. Lossy, if prices changed since.** The live column goes back to 2 decimals: `1.255` becomes `1.26`, and values under `0.005` become `0`. The exact values stay in `PRICE_V3`, and the earlier originals stay in `PRICE_OLD`.

```sql
ALTER TABLE product ADD (price_rb NUMBER(38,2));
UPDATE product SET price_rb = ROUND(price, 2);
COMMIT;
ALTER TABLE product RENAME COLUMN price TO price_v3;
ALTER TABLE product RENAME COLUMN price_rb TO price;
```

If D stops between the two renames, run the last line again. If it stops earlier, `PRICE` is still correct.

**E. Database damaged:** use the restored volume. Writes made after the backup are not in it, so keep the original volume.

## Hibernate after the migration

- **Success:** `PRICE` matches the entity, so no `modify price` statement and no `ORA-01440` should appear. `ddl-auto=update` never drops or renames, so `PRICE_OLD` and the backup table are ignored.
- **After rollback C or D:** the `ORA-01440` warning returns and the app runs with 2 decimals.
- **In state B:** do not start the app. Hibernate would add an empty `PRICE`.
- **Safer first start:** set `$env:SPRING_JPA_HIBERNATE_DDL_AUTO='validate'`, which alters nothing and fails if a column is missing. It is not a precision check, so also run the column query.

