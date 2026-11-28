# Contact Manager: backend

Spring Boot REST API (Java 21, MySQL 8).

## Setup (once)

1. **Create the database user.** Open `db/create-user.sql`, replace `CHANGE_ME` with your own password
   in a local copy (do not commit it), then run it as a MySQL admin:

   ```bash
   mysql -u root -p < db/create-user.sql
   ```

2. **Create the tables:**

   ```bash
   mysql -u root -p < db/schema.sql
   ```

   In PowerShell `<` does not work; use `Get-Content db\schema.sql | mysql -u root -p`.

If the database was created before the `token_version` column existed, upgrade it once (instead of step 2):
run `db/upgrade-001-token-version.sql` against `contact_db`.

## Environment variables

Secrets are never stored in the repository.

| Variable | Meaning |
|---|---|
| `DB_PASSWORD` | the password chosen for `contact_user` |
| `JWT_SECRET` | any random text of at least 32 characters, used to sign login tokens |

PowerShell example (current terminal only):

```powershell
$env:DB_PASSWORD = "your-database-password"
$env:JWT_SECRET  = "a-long-random-text-of-at-least-32-characters"
```

## Run and test

```bash
./mvnw spring-boot:run    # starts the API on http://localhost:8080
./mvnw test               # runs the tests
```

On Windows use `.\mvnw`. The tests use an in-memory H2 database, so they need neither MySQL nor the
variables above.

## Trash clean-up

Deleted contacts can be recovered for 30 days. A scheduled job (`TrashCleanupJob`) removes older ones
permanently: it runs one minute after the application starts and then every 24 hours. It locks the rows
it is about to delete, so it cannot remove a contact that is being restored at the same moment. No manual
step is needed.

## Maven Wrapper note

`mvnw` and `mvnw.cmd` are the Apache Maven Wrapper scripts (3.3.4) with a few **local changes**, marked
`local change` in the files:

- a user name and password are sent only over HTTPS, and only to the host of the download address
  (not to another host it redirects to);
- `mvnw` does not give this login to a proxy that asks for one;
- `mvnw` puts the downloaded Maven in place with one rename, and `mvnw.cmd` also works in folders with `[ ]`;
- `mvnw` needs `unzip` while `distributionSha256Sum` is set, because that checksum is for the `.zip` file
  (without `unzip` it stops with a message before downloading);
- `mvnw.cmd` works in folders whose name contains an apostrophe, and stops when the download fails.

Regenerating the wrapper (`mvn wrapper:wrapper`) overwrites these changes. `MavenWrapperProtectionTest`
fails when that happens, so **run `./mvnw test` after regenerating**. To get the changes back, restore both
scripts from Git (`git restore --source=<last good commit> mvnw mvnw.cmd`), or apply the lines marked
`local change` again to the new scripts.
The downloaded Maven distribution is verified with `distributionSha256Sum`
(`.mvn/wrapper/maven-wrapper.properties`).

`MVNW_REPOURL`, `MVNW_USERNAME` and `MVNW_PASSWORD` are only for private Maven mirrors. This project does
not need any of them.

## SQL Server instead of MySQL

1. Create the tables with `db/schema-sqlserver.sql`.
2. Create the account the application logs in with (run once as an administrator; SQL Server authentication
   must be enabled). Use your own password and do not commit it:

   ```sql
   CREATE LOGIN contact_user WITH PASSWORD = 'CHANGE_ME';
   GO
   USE contact_db;
   CREATE USER contact_user FOR LOGIN contact_user;
   ALTER ROLE db_datareader ADD MEMBER contact_user;
   ALTER ROLE db_datawriter ADD MEMBER contact_user;
   ```

Tests always use the in-memory database, also when this profile is switched on.

Then, before starting, set `DB_PASSWORD`, set `SPRING_PROFILES_ACTIVE=sqlserver`, and set `DB_USERNAME` only
if the account is not `contact_user`. This path has not been tested
against a running SQL Server.
