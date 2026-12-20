# Job Mail Sender

A personal tool that sends personalised job-application emails (HTML body + resume attached) to many recruiters.
You enter the recruiters in a web page (Angular + PrimeNG), the Spring Boot backend receives them and sends the emails.

---

## 1. Purpose

Applying to many recruiters by hand is slow and error-prone. This tool:

- sends one personalised email per recruiter (`{{recruiterName}}`, `{{companyName}}` placeholders),
- attaches your resume to every email,
- never emails the same address twice (`sent-mails.txt`),
- retries temporary failures and stops immediately when the SMTP login is wrong,
- keeps a log of every success, failure and skip,
- lets you preview everything first with a **dry run** (nothing is sent or written).

Intended for personal use only: no database, no login, single user.

---

## 2. Requirements

### Functional

| # | Requirement |
|---|---|
| F1 | Accept recruiters (name, company, email) from the web UI: add many rows, or paste lines such as `Name, Company, email`. |
| F2 | Render an HTML email from a template with name and company placeholders (values are HTML-escaped). |
| F3 | Attach the resume PDF to every email. |
| F4 | Send via Gmail or Outlook SMTP. |
| F5 | Skip addresses that were already emailed (duplicate prevention, persisted after every successful send). |
| F6 | Retry failed sends (default 3 attempts, 10 s apart); do not retry invalid recipients; abort the whole batch on SMTP authentication failure. |
| F7 | Pause between emails (default 3 s) to avoid being flagged as spam. |
| F8 | Dry-run mode: preview without sending or writing any file. |
| F9 | Log results to `logs/mail-log.txt` and failures to `logs/failed-mails.txt`. |
| F10 | Show per-recipient results (SENT / FAILED / SKIPPED / PREVIEW / NOT TRIED) in the UI. |

### Non-functional

- **Error handling:** every failure is reported with a clear message; the API always returns the same JSON error shape.
- **Safety:** one send at a time (a second one gets HTTP 409), at most 100 recipients per request, input is validated and control characters are rejected, the SMTP password is never logged or returned.
- **Reliability:** a crash mid-send never causes duplicate emails.

### Prerequisites to run it

| Tool | Version |
|---|---|
| JDK | 21 or newer |
| Maven | 3.9+ |
| Node.js | 20.19+ (tested with 24) |
| npm | 10+ |
| Mail account | Gmail with an **App Password** (needs 2-Step Verification) or Outlook with SMTP AUTH enabled |

---

## 3. Technology

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3.3 (Spring Web, Spring Mail), Maven |
| Frontend | Angular 21, PrimeNG 21 (Aura theme, MIT licence), PrimeIcons, Reactive Forms, RxJS |
| Mail | Jakarta Mail via `JavaMailSender` (SMTP, STARTTLS 587 / SSL 465) |
| Tests | JUnit 5, Mockito |

> PrimeNG 22 uses a non-MIT licence and shows a licence badge, so the project is pinned to PrimeNG 21 / Angular 21.

---

## 4. Project structure

```
Job-mail-sender-main/
├── README.md                          <- this document
├── backend/                           <- Spring Boot REST API
│   ├── pom.xml
│   ├── email-template.html            <- email body template
│   ├── <your resume>.pdf              <- attached to every email
│   ├── sent-mails.txt                 <- auto-created: addresses already emailed
│   ├── logs/                          <- mail-log.txt, failed-mails.txt
│   └── src/main/
│       ├── resources/application.properties   <- ALL settings (SMTP, sender, files, retry) - PRIVATE
│       └── java/com/jobmail/
│           ├── Application.java       entry point
│           ├── config/                SMTP (JavaMailSender) setup
│           ├── model/                 Recruiter, AppSettings, BatchResult, RecipientResult, ...
│           ├── service/               Template, Mail, Bulk (orchestrator), SentMailRegistry, MailLog
│           ├── util/                  RetryExecutor, EmailValidator, HtmlUtils
│           ├── exception/             typed exceptions (Fatal, NonRetryable, Busy, Validation, ...)
│           └── web/                   MailController, request validator, GlobalExceptionHandler
└── frontend/                          <- Angular + PrimeNG UI
    ├── proxy.conf.json                <- forwards /api to http://localhost:8080 in dev
    └── src/app/                       app.ts / app.html / app.css, mail-api.service.ts, models.ts
```

### How it works

```
Browser (Angular + PrimeNG) --/api/mails/send--> Spring Boot --SMTP--> Gmail / Outlook --> recruiter
                                                     |
                       BulkMailService: duplicate check -> render template -> send (retry) -> log
```

For every recruiter in the request:

1. Already in `sent-mails.txt`? -> **SKIPPED**.
2. Dry run? -> preview only.
3. Render subject and body, attach the resume, send (up to N attempts).
4. Success -> address appended to `sent-mails.txt` immediately and logged as `SUCCESS`.
5. Final failure -> logged as `FAILED` (not added to `sent-mails.txt`, so sending again retries it).
6. SMTP authentication failure -> **abort**; remaining recipients are reported as **NOT TRIED**.

---

## 5. How to use

### 5.1 One-time setup: `backend/src/main/resources/application.properties`

All settings live in this one file, under the `jobmail.` prefix:

```properties
jobmail.username=yourmail@gmail.com
jobmail.password=YOUR_APP_PASSWORD      # Gmail App Password, no spaces
jobmail.host=smtp.gmail.com
jobmail.port=587
jobmail.from-name=Your Name
jobmail.subject=Application for Java Full Stack Developer Position
jobmail.resume-file=YourResume.pdf
```

Gmail App Password: enable 2-Step Verification at https://myaccount.google.com/security, then create a password at https://myaccount.google.com/apppasswords.
Outlook: `jobmail.host=smtp.office365.com`, port `587`, SMTP AUTH enabled.

| Key | Default | Meaning |
|---|---|---|
| `jobmail.username` / `jobmail.password` | (required) | SMTP login |
| `jobmail.host` / `jobmail.port` | smtp.gmail.com / 587 | SMTP server |
| `jobmail.from-name` | empty | Sender display name |
| `jobmail.subject` | Application for Java Full Stack Developer Position | Subject (supports placeholders) |
| `jobmail.template-file` | email-template.html | Email body template |
| `jobmail.resume-file` | resume.pdf | Attachment |
| `jobmail.sent-file` | sent-mails.txt | Duplicate-tracking file |
| `jobmail.log-file` / `jobmail.failed-file` | logs/mail-log.txt / logs/failed-mails.txt | Log files |
| `jobmail.retry-attempts` | 3 | Attempts per email |
| `jobmail.retry-delay` | 10s | Wait between attempts |
| `jobmail.delay-between-mails` | 3s | Pause between emails |
| `server.port` | 8080 | Backend port |

File paths are relative to the folder the backend is started from (`backend/`).

**Template:** edit `backend/email-template.html`. Only `{{recruiterName}}` and `{{companyName}}` are supported; any other `{{...}}` is rejected before sending. Empty values fall back to "there" / "your company".

> `application.properties` is compiled into the jar, so after changing it run `mvn package` again (or use `mvn spring-boot:run`) and restart the backend. Do not commit this file with a real password.

### 5.2 Start the backend

```powershell
cd backend
mvn package                                   # builds target\job-mail-sender.jar and runs the tests
java -jar target\job-mail-sender.jar          # API on http://localhost:8080
```

Always start it from the `backend` folder so the relative file paths resolve. For development you can use `mvn spring-boot:run` instead.

### 5.3 Start the frontend

```powershell
cd frontend
npm install        # first time only
npm start          # UI on http://localhost:4200
```

### 5.4 Send emails from the UI

Open http://localhost:4200, then:

1. Check the header card: sender, subject and resume status (**found** / **missing**).
2. Fill the rows (name, company, email) or click **Add recruiter**; remove a row with the **x** button.
3. Many at once: click **Paste multiple** and paste one recruiter per line, e.g. `Ashish, TCS, ashish@tcs.com` (comma, semicolon or tab separated - works when pasting from Excel; a line with only an email is fine too).
4. Optional: switch on **Dry run** to preview without sending.
5. Click **Send** (or **Preview**) and confirm. Keep the page open until it finishes.
6. Read the **Results** table. **Remove sent rows** clears the rows that were sent or skipped so you can fix and resend only the rest.

Tip: test with your own email as the only recruiter first.

### 5.5 REST API

| Method | URL | Purpose |
|---|---|---|
| GET | `/api/mails/info` | Sender, subject, resume name/status, max recipients |
| POST | `/api/mails/send` | Send (or preview) a list of recruiters |

```json
POST /api/mails/send
{ "recruiters": [ { "name": "Ashish", "company": "TCS", "email": "ashish@tcs.com" } ], "dryRun": false }
```

Response:

```json
{ "dryRun": false, "total": 1, "sent": 1, "failed": 0, "skipped": 0, "previewed": 0, "aborted": false,
  "results": [ { "email": "ashish@tcs.com", "status": "SENT", "message": "Sent" } ] }
```

### 5.6 Error responses

All errors use one shape: `{ "timestamp", "status", "error", "message", "fieldErrors": [ { "index", "field", "message" } ] }`.

| HTTP | When | UI behaviour |
|---|---|---|
| 400 | Empty list, more than 100 recipients, invalid / duplicate email, bad characters, malformed JSON | Offending fields highlighted per row |
| 409 | Another send is still running | Toast + banner |
| 502 | SMTP login rejected (batch aborted) | Toast + banner |
| 500 | Server configuration problem (e.g. resume or template missing), unexpected error | Toast + banner with the reason |
| (none) | Backend not running | "Cannot reach the server" message |

---

## 6. Using it for a different person (other name, email, resume)

Nothing personal is hard-coded in the Java or Angular code. Everything lives in three places inside `backend/`: `application.properties`, `email-template.html` and the resume PDF.

1. **Put the new resume in `backend/`**, e.g. `backend/Priya_Resume.pdf`. (The file name is what the recruiter sees as the attachment name.)
2. **Edit `backend/src/main/resources/application.properties`:**
   ```properties
   jobmail.username=priya@gmail.com          # the new sender email
   jobmail.password=NEW_APP_PASSWORD         # App Password of THAT Gmail account (no spaces)
   jobmail.from-name=Priya Sharma            # name shown in the recruiter's inbox
   jobmail.subject=Application for Java Developer Position   # optional
   jobmail.resume-file=Priya_Resume.pdf      # the new resume file name
   ```
   - The App Password must be created from the **new** Gmail account (2-Step Verification on -> https://myaccount.google.com/apppasswords). The old password will not work.
   - For Outlook use `jobmail.host=smtp.office365.com`, `jobmail.port=587`.
3. **Edit `backend/email-template.html`:** replace the personal text - experience, current company, skills, strengths, and the signature at the bottom (name and phone number). Keep `{{recruiterName}}` and `{{companyName}}`; do not add other `{{...}}` placeholders.
4. **Reset the history** so the new person starts clean:
   - Delete `backend/sent-mails.txt` (otherwise recruiters emailed by the previous person are skipped).
   - Optionally delete the `backend/logs/` files.
5. **Rebuild and restart the backend:** stop it (`Ctrl+C`), then `mvn package` and `java -jar target\job-mail-sender.jar` from `backend/`. The UI header ("From", "Subject", "Resume") shows the new details automatically; no frontend change is needed.
6. **Check before sending:** the UI header should show the new sender and `Resume: found`. Run a **Dry run** first, then send one real email to yourself.

Optional: keep the password out of the file by using an environment variable instead. Set `jobmail.password=${MAIL_PASSWORD}` in `application.properties` and start the backend with `$env:MAIL_PASSWORD="your-app-password"` set in that terminal. Spring Boot also accepts `JOBMAIL_PASSWORD` directly, which overrides the file value.

---

## 7. Common tasks

| Goal | How |
|---|---|
| Resend to someone | Delete their line from `backend/sent-mails.txt` |
| Start fresh | Delete `backend/sent-mails.txt` |
| Retry only failures | Send again - failed addresses were never marked as sent |
| Run the tests | `cd backend; mvn test` |
| Production build of the UI | `cd frontend; npm run build` (output in `frontend/dist`) |

---

## 8. Troubleshooting

| Problem | Fix |
|---|---|
| `set a real 'jobmail.username'` / `jobmail.password` | Replace the sample values in `application.properties` and rebuild |
| `SMTP authentication failed` | Use a Gmail App Password; for Outlook enable SMTP AUTH |
| `Mail server connection failed` / timeouts | Check internet / VPN / firewall; port 587 must be reachable |
| `Resume not found` / `Template file not found` | Start the backend from the `backend` folder or fix the paths in `application.properties` |
| `Unknown placeholder {{...}}` | Use only `{{recruiterName}}` and `{{companyName}}` |
| Backend fails to start with a binding error | A value in `application.properties` is invalid (e.g. `jobmail.retry-delay` must look like `10s`) |
| UI shows "Cannot reach the server" | Start the backend and check port 8080 is free |
| Port 8080 already in use | Change `server.port` in `application.properties` and the target in `frontend/proxy.conf.json` |
| PowerShell blocks `npm` | Use `npm.cmd` instead of `npm` |
| Gmail daily limit | About 500 emails/day for personal accounts; send in small batches |

---

## 9. Security notes

- `application.properties` contains your mail password: never commit or share it, and keep it out of Git (or use the environment-variable option above).
- The password is never printed, logged or returned by the API.
- The API has no authentication and is meant to run on `localhost` only. Do not expose port 8080 to a network.
- Send only to recruiters who asked for resumes; avoid unsolicited mass mailing.
