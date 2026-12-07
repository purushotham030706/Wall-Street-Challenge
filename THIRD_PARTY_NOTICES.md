# Third-Party Notices and Licensing

**Project:** Wall Street Challenge  
**Copyright:** Copyright © 2026 Purushotham M. All Rights Reserved.  

This document lists third-party open-source dependencies, frontend libraries, optional CLI tooling, and external market data sources used by **Wall Street Challenge**, based on Maven dependency resolution (`.\mvnw.cmd -B dependency:tree`) and local artifact inspection.

---

## 1. Direct Maven Dependencies (`pom.xml`)

| Artifact | Version | Scope | License | Official Reference | Attribution / Redistribution Conditions |
|---|---|---|---|---|---|
| `javax.servlet:javax.servlet-api` | `4.0.1` | `provided` | CDDL-1.0 OR GPL-2.0-only WITH Classpath-exception-2.0 | https://oss.oracle.com/licenses/CDDL+GPL-1.1 | Provided by Tomcat 9 container at runtime; not packaged in WAR. |
| `javax.servlet.jsp:javax.servlet.jsp-api` | `2.3.3` | `provided` | CDDL-1.0 OR GPL-2.0-only WITH Classpath-exception-2.0 | https://oss.oracle.com/licenses/CDDL+GPL-1.1 | Provided by Tomcat 9 container at runtime; not packaged in WAR. |
| `javax.servlet:jstl` | `1.2` | `compile` | CDDL-1.0 (verified in `META-INF/LICENSE.txt`) | https://opensource.org/licenses/CDDL-1.0 | Packaged in `WEB-INF/lib`. Preserve CDDL notice; source availability applies if modified. |
| `com.mysql:mysql-connector-j` | `8.4.0` | `compile` | **GPL-2.0-only WITH Universal-FOSS-exception-1.0** | https://www.gnu.org/licenses/gpl-2.0.txt & https://oss.oracle.com/licenses/universal-foss-exception | **CRITICAL:** See Section 4 below regarding proprietary WAR distribution vs. Oracle commercial licensing or FOSS exception eligibility. |
| `com.zaxxer:HikariCP` | `5.1.0` | `compile` | Apache-2.0 | https://www.apache.org/licenses/LICENSE-2.0.txt | Packaged in WAR. Preserve copyright/license notice and `NOTICE` file if present. |
| `org.mindrot:jbcrypt` | `0.4` | `compile` | ISC | https://opensource.org/licenses/isc-license | Packaged in WAR. Preserve copyright notice and permission notice in redistributions. |
| `com.fasterxml.jackson.core:jackson-databind` | `2.17.2` | `compile` | Apache-2.0 | https://www.apache.org/licenses/LICENSE-2.0.txt | Packaged in WAR. Preserve Apache-2.0 license and notice. |
| `org.slf4j:slf4j-api` | `2.0.13` | `compile` | MIT (verified in `slf4j-bom-2.0.13.pom` & `META-INF/LICENSE.txt`) | https://opensource.org/licenses/MIT | Packaged in WAR. Preserve MIT copyright and permission notice. |
| `org.junit.jupiter:junit-jupiter` | `5.10.2` | `test` | EPL-2.0 | https://www.eclipse.org/legal/epl-v20.html | Test-only; not packaged in WAR. |

---

## 2. Transitive Maven Dependencies

| Artifact | Version | Parent | Scope | License | Notes |
|---|---|---|---|---|---|
| `com.google.protobuf:protobuf-java` | `3.25.1` | `mysql-connector-j` | `compile` | BSD-3-Clause (verified in `protobuf-parent-3.25.1.pom`) | Packaged in WAR. Preserve BSD-3-Clause copyright notice. |
| `com.fasterxml.jackson.core:jackson-annotations` | `2.17.2` | `jackson-databind` | `compile` | Apache-2.0 | Packaged in WAR. |
| `com.fasterxml.jackson.core:jackson-core` | `2.17.2` | `jackson-databind` | `compile` | Apache-2.0 | Packaged in WAR. |
| `org.junit.jupiter:junit-jupiter-api` | `5.10.2` | `junit-jupiter` | `test` | EPL-2.0 | Test-only. |
| `org.junit.jupiter:junit-jupiter-params` | `5.10.2` | `junit-jupiter` | `test` | EPL-2.0 | Test-only. |
| `org.junit.jupiter:junit-jupiter-engine` | `5.10.2` | `junit-jupiter` | `test` | EPL-2.0 | Test-only. |
| `org.junit.platform:junit-platform-commons` | `1.10.2` | `junit-jupiter-api` | `test` | EPL-2.0 | Test-only. |
| `org.junit.platform:junit-platform-engine` | `1.10.2` | `junit-jupiter-engine` | `test` | EPL-2.0 | Test-only. |
| `org.opentest4j:opentest4j` | `1.3.0` | `junit-jupiter-api` | `test` | Apache-2.0 | Test-only. |
| `org.apiguardian:apiguardian-api` | `1.1.2` | `junit-jupiter-api` | `test` | Apache-2.0 | Test-only. |

---

## 3. Frontend Libraries, Build Tooling & Optional Python Loader

| Component | Version / Source | License | Usage & Notes |
|---|---|---|---|
| **TradingView Lightweight Charts** | `4.2.1` (CDN: `unpkg.com/lightweight-charts@4.2.1`) | Apache-2.0 | Loaded at runtime in browser by JSPs. Requires preserving TradingView attribution/notice per Apache-2.0. |
| **Apache Maven Wrapper** | `.mvn/wrapper/` | Apache-2.0 | Build tooling only; not packaged in WAR. |
| **`yfinance`** (Python) | CLI only (`scripts/load_real_nse_history.py`) | Apache-2.0 | Optional data ingestion script; not packaged in WAR. |
| **`mysql-connector-python`** (Python) | CLI only (`scripts/load_real_nse_history.py`) | GPL-2.0-only WITH Universal-FOSS-exception-1.0 | Optional data ingestion script; not packaged in WAR. |

---

## 4. Critical Assessment: MySQL Connector/J 8.4.0 (`GPL-2.0-only WITH Universal-FOSS-exception-1.0`)

- **Verified License:** `mysql-connector-j:8.4.0` is licensed under **GNU General Public License v2.0 (GPLv2)** with Oracle's **Universal FOSS Exception, v1.0** (verified directly in `META-INF`/root `LICENSE` inside `mysql-connector-j-8.4.0.jar`).
- **Why this matters for a Proprietary Application:**
  1. **Internal / Academic Demonstration Only:** Running the application locally on your own machine for university coursework or personal demonstration does **not** constitute distribution under GPLv2.
  2. **External Distribution / Packaging (`wall-street-challenge.war`):** Because `mysql-connector-j:8.4.0` has `compile` scope in `pom.xml`, Maven packages `mysql-connector-j-8.4.0.jar` inside `WEB-INF/lib/` of `wall-street-challenge-0.1.0-SNAPSHOT.war` and Java code links to it via JDBC (`com.mysql.cj.jdbc.Driver`).
  3. **Universal FOSS Exception Inapplicability to Proprietary Licenses:** Oracle's Universal FOSS Exception v1.0 permits combining MySQL Connector/J only with works licensed under specific **OSI-approved FOSS licenses** listed in the exception. A **proprietary ("All Rights Reserved")** license does **not** qualify for the Universal FOSS Exception.
  4. **Compliance Options if Distributing Externally:**
     - **Option A (Commercial License):** Obtain a commercial OEM/distribution license for MySQL Connector/J from Oracle before distributing a proprietary WAR.
     - **Option B (Remove Bundling / Container-Provided Driver):** Do not bundle `mysql-connector-j` inside the distributed WAR; require the deployer to install a compatible JDBC driver independently in Tomcat's `$CATALINA_HOME/lib` (though legal counsel should still review whether direct driver class references create a derivative work under GPLv2).
     - **Option C (Alternative Permissively Licensed Driver):** Replace `mysql-connector-j` with an LGPL/permissive MySQL-compatible JDBC driver if proprietary distribution is planned (note: LGPL-2.1 has different linking obligations; consult legal counsel).

---

## 5. External Market Data Sources & Restrictions

- **Yahoo Finance (via `yfinance` in `scripts/load_real_nse_history.py`):**
  - Historical daily OHLCV bars for NSE/BSE and global instruments are fetched from Yahoo Finance public endpoints.
  - **Ownership & Restrictions:** Yahoo Finance data is **not** owned by Purushotham M. and is **not** licensed under `LICENSE`. Yahoo's Terms of Service restrict automated scraping, commercial use, and redistribution of market data. Use is strictly for personal/academic simulation and must not be redistributed or resold.
- **Simulated Market Data (`DemoMarketService`):**
  - Forward simulated prices and fallback bars are generated algorithmically in Java and labelled `SIMULATED MARKET DATA`.
