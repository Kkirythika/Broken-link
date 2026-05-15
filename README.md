# 🔗 Broken Link Detection & Auto Replacement System

> **Remote Summer Internship — Task 7**  


---

## 📌 Project Overview

A production-ready **Spring Boot** application that scans 50,000+ URLs in parallel, detects broken links, and automatically suggests replacements using a 3-layer strategy. Built with real-world scalability patterns including thread pooling, rate limiting, retry mechanisms, and a live monitoring dashboard.

---

## ✅ Features

| Feature | Status |
|---------|--------|
| Scan 50,000+ links | ✅ |
| Parallel processing (50 threads) | ✅ |
| HEAD → GET fallback | ✅ |
| Broken link detection (404/500/DNS/Timeout) | ✅ |
| Redirect detection & following (301/302) | ✅ |
| Auto-replacement (3-layer strategy) | ✅ |
| Rate limiting per domain | ✅ |
| Retry mechanism (max 2 retries) | ✅ |
| Real-time dashboard UI | ✅ |
| CSV file upload | ✅ |
| Built-in 50k dataset | ✅ |
| H2 / MySQL database | ✅ |
| REST API | ✅ |
| Domain-wise failure stats | ✅ |
| Manual replacement review | ✅ |
| Auto retry scheduler | ✅ |

---

## 🏗️ System Architecture

```
┌─────────────────────────────────────────────────────────┐
│                   REST API Layer                         │
│          LinkCheckerController  (Spring MVC)             │
└──────────┬──────────────────────────┬───────────────────┘
           │                          │
  ┌────────▼────────┐      ┌──────────▼──────────┐
  │   ScanService   │      │ AutoReplacementSvc   │
  │  (orchestrates) │      │  (3-layer strategy)  │
  └────────┬────────┘      └──────────┬───────────┘
           │                          │
  ┌────────▼────────┐                 │
  │ LinkCrawlerSvc  │                 │
  │ (HTTP checks)   │                 │
  └────────┬────────┘                 │
           │                          │
  ┌────────▼──────────────────────────▼──────┐
  │         Database Layer (JPA/H2)           │
  │   links  │  scan_sessions  │  replacements│
  └───────────────────────────────────────────┘

Background Jobs:
  RetryScheduler → retry broken links every 30 min
```

### Data Flow

```
URLs Input
   ↓
De-duplicate
   ↓
Save as PENDING → DB
   ↓
Split into batches (200 each)
   ↓
50 Threads (parallel)
   ↓
HEAD request → fallback GET
   ↓
Classify: VALID / BROKEN / REDIRECTED / TIMEOUT / DNS_FAILURE
   ↓
Save results → DB
   ↓
Auto-Replacement for broken links
   ↓
Dashboard shows live progress
```

---

## 📁 Project Structure

```
broken-link-system/
├── pom.xml
├── sample_links.csv                          # 20 sample URLs
├── README.md
├── src/
│   ├── main/
│   │   ├── java/com/linkchecker/
│   │   │   ├── LinkCheckerApplication.java   # Main entry point
│   │   │   ├── config/
│   │   │   │   └── AsyncConfig.java          # Thread pool (50 core, 200 max)
│   │   │   ├── controller/
│   │   │   │   └── LinkCheckerController.java # REST API endpoints
│   │   │   ├── dto/
│   │   │   │   ├── ScanRequest.java
│   │   │   │   ├── ScanResponse.java
│   │   │   │   ├── LinkResultDto.java
│   │   │   │   └── ReplacementDto.java
│   │   │   ├── model/
│   │   │   │   ├── Link.java                 # URL entity
│   │   │   │   ├── ScanSession.java          # Scan job entity
│   │   │   │   └── Replacement.java          # Replacement entity
│   │   │   ├── repository/
│   │   │   │   ├── LinkRepository.java
│   │   │   │   ├── ScanSessionRepository.java
│   │   │   │   └── ReplacementRepository.java
│   │   │   ├── scheduler/
│   │   │   │   └── RetryScheduler.java       # Auto retry every 30 min
│   │   │   └── service/
│   │   │       ├── ScanService.java          # Orchestration + batching
│   │   │       ├── LinkCrawlerService.java   # HTTP check engine
│   │   │       ├── AutoReplacementService.java # 3-layer replacement
│   │   │       ├── CsvImportService.java     # CSV parser
│   │   │       └── LoggingService.java       # Log results
│   │   └── resources/
│   │       ├── application.properties
│   │       ├── large_links_50000.csv         # Built-in 50k dataset
│   │       └── static/
│   │           └── index.html                # Live dashboard UI
│   └── test/
│       └── java/com/linkchecker/
│           └── LinkCheckerApplicationTests.java
```

---

## 🚀 Quick Start

### Prerequisites

```bash
java -version   # Java 17+
mvn -version    # Maven 3.8+
```

### Run the Application

```bash
cd E:\broken-link-system-final\final-project
mvn clean spring-boot:run
```

### Success Output

```
Started LinkCheckerApplication in ~22 seconds
Tomcat started on port(s): 8080
```

---

## 🖥️ Dashboard

```
http://localhost:8080/index.html
```

### Dashboard Tabs

| Tab | What it shows |
|-----|--------------|
| 📊 Dashboard | KPI cards + live progress bar + recent sessions |
| 📁 Upload & Scan | CSV upload / paste URLs / load 50k dataset |
| 🔍 Results | Paginated link results with status filter |
| 🔄 Replacements | Approve / reject replacement suggestions |
| 🌐 Domains | Domain-wise broken link bar chart |

### Progress Bar Example

```
Total Links   : 50,000
Processed     : 32,000
Valid         : 28,000
Broken        : 2,400
Redirected    : 1,600
Progress      : ████████████████████░░░░░░░░░ 64%
```

---

## 🔌 REST API Reference

### Start Scan (JSON)
```bash
curl -X POST http://localhost:8080/api/scan-links \
  -H "Content-Type: application/json" \
  -d '{"name":"My Scan","urls":["https://example.com","https://httpstat.us/404"]}'
```

### Start Scan (CSV Upload)
```bash
curl -X POST http://localhost:8080/api/scan-links/csv \
  -F "file=@E:\broken-link\broken-link\sample_links.csv"
```

### Load Built-in 50,000 Dataset
```bash
curl -X POST http://localhost:8080/api/scan-links/builtin
```

### Check Progress
```bash
curl http://localhost:8080/api/scan-status/{sessionId}
```

### Get Results
```bash
curl http://localhost:8080/api/results/{sessionId}
curl http://localhost:8080/api/results/{sessionId}?status=BROKEN
curl http://localhost:8080/api/results/{sessionId}?status=VALID
```

### Replacements
```bash
curl http://localhost:8080/api/replacements/{sessionId}
curl -X PUT http://localhost:8080/api/replacements/{id}/approve
curl -X PUT http://localhost:8080/api/replacements/{id}/reject
```

### Health Check
```bash
curl http://localhost:8080/api/health
# {"status":"UP","service":"Broken Link Detection System"}
```

---

## 🗄️ Database Schema

### `links` table
| Column | Type | Description |
|--------|------|-------------|
| id | BIGINT PK | Auto-increment |
| original_url | VARCHAR(2048) | URL as provided |
| scan_session_id | VARCHAR(36) | FK to scan_sessions |
| status | VARCHAR(20) | VALID/BROKEN/REDIRECTED/TIMEOUT/DNS_FAILURE |
| http_status_code | INTEGER | 200, 404, 500 etc. |
| final_url | VARCHAR(2048) | URL after redirects |
| response_time_ms | BIGINT | Response time in ms |
| retry_count | INTEGER | Number of retries |
| error_message | VARCHAR(1024) | Error detail |
| checked_at | TIMESTAMP | Last check time |

### `scan_sessions` table
| Column | Type | Description |
|--------|------|-------------|
| session_id | VARCHAR(36) PK | UUID |
| total_links | INTEGER | Total URLs |
| processed_links | INTEGER | Checked so far |
| valid_count | INTEGER | Valid links |
| broken_count | INTEGER | Broken links |
| redirected_count | INTEGER | Redirected links |
| timeout_count | INTEGER | Timed out |
| session_status | VARCHAR(20) | QUEUED/RUNNING/COMPLETED/FAILED |
| started_at | TIMESTAMP | Scan start time |
| completed_at | TIMESTAMP | Scan end time |

### `replacements` table
| Column | Type | Description |
|--------|------|-------------|
| id | BIGINT PK | Auto-increment |
| old_url | VARCHAR(2048) | Broken URL |
| new_url | VARCHAR(2048) | Suggested URL |
| confidence_score | DOUBLE | 0.50 / 0.75 / 1.0 |
| replacement_type | VARCHAR(30) | PREDEFINED_MAPPING/PATTERN_BASED/SEARCH_BASED |
| review_status | VARCHAR(20) | PENDING_REVIEW/APPROVED/REJECTED |
| scan_session_id | VARCHAR(36) | Session reference |
| manually_reviewed | BOOLEAN | Human reviewed? |

---

## ♻️ Auto-Replacement Strategy

```
Broken URL → Layer 1 (Predefined Map, confidence 1.0)
           → Layer 2 (Regex Pattern,   confidence 0.75)
           → Layer 3 (Keyword Search,  confidence 0.50)
           → Save for Manual Review
```

| Layer | Strategy | Confidence | Example |
|-------|----------|------------|---------|
| 1 | Predefined Mapping | 1.0 | `old.com/page` → `new.com/page` |
| 2 | Pattern-Based Regex | 0.75 | `/old-blog/X` → `/blog/X` |
| 3 | Keyword Search | 0.50 | slug keywords → search URL |

---

## ⚡ Performance Design

| Challenge | Solution |
|-----------|----------|
| 50k+ links too slow | 50 core / 200 max threads |
| Same domain blocked | Rate limit: 200ms between requests per domain |
| HEAD rejected | Fallback to GET automatically |
| Network failures | Max 2 retries with backoff |
| Redirect loops | Max 5 hops + visited URL set |
| Memory overload | Batch size 200, save before next batch |
| Stale broken links | RetryScheduler every 30 minutes |

---

## 📊 Built-in Dataset

File: `large_links_50000.csv`

| Type | Count |
|------|-------|
| Total URLs | 49,999 |
| Valid | ~39,399 |
| Broken (404/500) | ~3,774 |
| Redirects (301/302) | ~3,546 |
| DNS Failures | ~3,281 |

Domains: Google, GitHub, YouTube, LinkedIn, Reddit, Wikipedia, Amazon, Twitter, StackOverflow, Microsoft

---

## 🛢️ H2 Console

```
URL      : http://localhost:8080/h2-console
JDBC URL : jdbc:h2:mem:linkchecker
Username : sa
Password : (blank)
```

---

## 🔧 Common Issues

| Error | Fix |
|-------|-----|
| Port 8080 in use | Change `server.port=9090` in properties |
| BUILD FAILURE | Run `mvn clean spring-boot:run` |
| Valid = 0 on dashboard | Replace `ScanService.java` with fixed version |
| URISyntaxException | Replace `LinkCrawlerService.java` with fixed version |
| Dashboard not loading | Use `http://localhost:8080/index.html` |

---

## 📋 Evaluation Criteria

| Area | Weight | Implementation |
|------|--------|---------------|
| Scalability | 30% | 50-thread pool, batch 200, queue 10k, 50k+ URLs |
| Accuracy | 25% | HEAD+GET fallback, redirect follow, DNS/timeout detection |
| Performance | 25% | Parallel async, domain rate limiting, batch processing |
| Design Clarity | 20% | Layered architecture, REST API, DTOs, Javadoc |

### Bonus ✅
- ✅ Dashboard showing broken links
- ✅ Domain-wise failure statistics
- ✅ Auto retry scheduling (every 30 min)
- ✅ Manual replacement review

---

## 👨‍💻 Tech Stack

| Technology | Version | Purpose |
|------------|---------|---------|
| Java | 17 | Core language |
| Spring Boot | 3.2.5 | Web framework |
| Spring Data JPA | 3.2.5 | Database ORM |
| H2 Database | Runtime | In-memory DB |
| Java HttpClient | Built-in | HTTP requests |
| ThreadPoolTaskExecutor | Spring | Parallel processing |
| HTML / CSS / JS | Vanilla | Dashboard UI |
| Maven | 3.8+ | Build tool |