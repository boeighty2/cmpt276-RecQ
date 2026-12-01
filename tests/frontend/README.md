# Epic 3 browser tests

Run from the repository root with Java 21 and Maven Wrapper:

```sh
./mvnw -DskipTests package
./mvnw -f tests/frontend/pom.xml exec:java -Dexec.mainClass=com.microsoft.playwright.CLI -Dexec.classpathScope=test -Dexec.args="install chromium"
./mvnw -f tests/frontend/pom.xml test
```

The tests launch the packaged RecQ application on a random local port with a separate in-memory H2 database. They use the dev staff login, disable demo seeding, and stop the test server afterward. They do not use Render or existing local data.

Run `./mvnw clean test` separately for the main Java test suite. Browser test reports are in `tests/frontend/target/surefire-reports`.
