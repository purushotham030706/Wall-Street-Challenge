# Wall Street Challenge — Local Development Environment Setup

Target stack: **Java 17 · Maven 3.8+ · MySQL 8.0.19+ · Apache Tomcat 9 (`javax.servlet` 4.0 / JSP 2.3) · JDBC**

> **Tomcat 9 Compatibility Note:** Do **not** migrate to Tomcat 10+ or `jakarta.servlet.*`. `pom.xml` and `src/main/webapp/WEB-INF/web.xml` target Servlet 4.0 (`javax.servlet-api:4.0.1`), JSP 2.3 (`javax.servlet.jsp-api:2.3.3`), and JSTL `1.2` for Apache Tomcat 9.

---

## 1. Required Local Tools (Windows)

| Tool | Required Version | Status Check Command | Installation Option |
| --- | --- | --- | --- |
| Java JDK | 17 (LTS) | `java -version` | Already installed (`17.0.12` verified) |
| Git | 2.x | `git --version` | Already installed (`2.55.0.windows.5` verified) |
| Apache Maven | 3.8+ (recommend 3.9.x) | `mvn -version` | Download binary ZIP from https://maven.apache.org/download.cgi (not in `winget` catalog) |
| MySQL Server + Client | 8.0.19+ | `mysql --version` | `winget install Oracle.MySQL` (verified `8.4.9` in `winget`) or MySQL Installer |
| Apache Tomcat | 9.0.x (NOT 10/11) | `%CATALINA_HOME%\bin\version.bat` | Download Tomcat 9 Core ZIP from https://tomcat.apache.org/download-90.cgi (not in `winget` catalog) |

---

## 2. Generate Portable Maven Wrapper (Once Maven 3.8+ Is Installed)

After extracting Apache Maven and adding its `bin` folder to `PATH`:

```powershell
mvn -N wrapper:wrapper -Dmaven=3.9.9
```

This generates `mvnw`, `mvnw.cmd`, and `.mvn/wrapper/` so future builds work without a global Maven installation (`./mvnw.cmd clean verify package`).

---

## 3. Environment-Variable-Based MySQL Configuration

Copy [`.env.example`](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/.env.example) to `.env` (already excluded by [`.gitignore`](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/.gitignore)) or export variables in your shell / Tomcat `bin/setenv.bat`. **Never commit `.env` or real passwords.**

### Development Database (`wsc`)

- `WSC_DB_URL=jdbc:mysql://localhost:3306/wsc?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC`
- `WSC_DB_USER=wsc_app`
- `WSC_DB_PASSWORD=<strong-password>`

### Isolated Test Database (`wsc_test` / `wsc_verification`)

`DatabaseConfig.loadTest()` and `DatabaseValidationIT` read separate test variables and refuse targeting `wsc` directly:

- `WSC_TEST_DB_URL=jdbc:mysql://localhost:3306/wsc_test?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC`
- `WSC_TEST_DB_USER=<test-user>`
- `WSC_TEST_DB_PASSWORD=<strong-test-password>`

Non-secret defaults live in:
- [`src/main/resources/config.properties`](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/main/resources/config.properties)
- [`src/test/resources/test-config.properties`](file:///c:/Users/puru/Desktop/Wall-Street-Challenge/src/test/resources/test-config.properties)

---

## 4. Build & Deploy to Apache Tomcat 9

```powershell
# 1. Run unit tests and package the WAR (without requiring MySQL)
mvn clean test package

# 2. Run live integration tests against isolated wsc_test / wsc_verification DB
mvn verify

# 3. Deploy target\wall-street-challenge-0.1.0-SNAPSHOT.war to Tomcat 9 webapps\
```
