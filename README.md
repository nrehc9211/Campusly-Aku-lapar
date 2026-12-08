# Campusly – Student Service Hub

WIX1002 FOP Hackathon (UM), Semester 1 2026/2027 · **Track 2: Campus Life & Student Services** · **SDG 4: Quality Education**

Campusly puts everyday student services in one place: finding competition teammates, lost and found, a second-hand market,
courses with attendance warnings, a calendar, a résumé builder and an AI campus assistant.
The backend is **Java only** (plain arrays, `.txt` files, no Collections). Students can use the **website** or a **text menu**.

![Main screen](docs/images/hub.jpg)

**Contents:** [Quick start](#quick-start) · [Demo accounts](#demo-accounts) · [AI setup](#ai-setup-ilmu) · [5-minute tour](#5-minute-tour) ·
[Requirements](#where-each-requirement-is) · [Features](#features-and-roles) · [Rules](#main-business-rules) · [AI](#how-the-ai-feature-works) ·
[Exceptions](#custom-exceptions) · [Architecture](#architecture) · [Data files](#data-files) · [Tests](#tests) · [Problems](#troubleshooting) · [Team](#team)

## Quick start
You need only a **JDK 17 or newer** (check with `java -version`). Node.js and other libraries are not needed.

| System | What to do |
|---|---|
| Windows | Double-click `run.bat` |
| Mac / Linux | `sh run.sh` |
| NetBeans | File > Open Project > this folder, then Run (the `nbproject` folder is included) |
| Any IDE / terminal | `javac -d out -sourcepath src src/app/Main.java` then `java -cp out app.Main` |

Run it **from this folder**, because it reads `data/` and `web/`. Then use either, or both at the same time:

- **Website:** open **http://localhost:8080** (it usually opens by itself).
- **Text menu:** in the window where Campusly was started, type a number and press Enter. `0` goes back, logs out or stops Campusly.

## Demo accounts
Passwords are plain text for this assignment only. Never use a real UM password.

| Role | Login | Password |
|---|---|---|
| Admin | `admin` | `admin123` |
| Student Ali Tan (has courses, low attendance, member of LoopLab) | `24000001` | `pass123` |
| Student Mei Lim (hosts LoopLab, has a pending join request) | `24000002` | `pass123` |
| Other students | `24000003` to `24000008` | `pass123` |

The log in page also has **Log in as Admin (demo)**. Java accepts it only on the computer that runs Campusly. `DEMO_ADMIN=0` in `config.txt` removes it.

## AI setup (ILMU)
Campusly works **without** a key: every AI feature then shows a Java fallback. To use the real AI:

1. Copy `config.example.txt` and name the copy `config.txt`.
2. Put your key from [console.ilmu.ai](https://console.ilmu.ai/) in it: `API_KEY=sk-...` (keep `AI_PROVIDER=ilmu`).
   If your plan covers only coding models, set `AI_MODEL=ilmu-glm-5.3-flash`.
3. Start Campusly again.

Or log in, press **Enter API key** at the top and paste a key. Java tests it, saves it in `config.txt` as `USER_KEY_<userId>=...` and uses it for that
account only (model `ilmu-glm-5.3-flash`). The page sees only the last 4 characters. **`config.txt` is git-ignored and must never be uploaded.**

## 5-minute tour
1. **Log in** as `24000001`. The main screen shows reminders and one red meteor for each course below 80% attendance.
2. **Spectrum courses:** press *Update* on a course, enter `14`. `InvalidInputException` appears, because a course has 13 classes. Red cards are below 80%.
3. **Teammate finder:** hover over a planet, open it, try *Find my fit*. Press *+ Host a team* to create one.
4. **Campus assistant:** ask *How many books can I borrow?* and look at the source number. Then ask *What time does the cafeteria in block Z close?*
   It does not know, so it offers **Send a question ticket**. Send it.
5. **Calendar:** add an activity that overlaps another one; it is saved and marked with "!".
6. **Admin:** log out and log in as `admin`. Open **Tickets**, answer the question and add keywords. Open **Report** and generate `data/report.txt`.
7. **Student again:** as `24000001`, ask the same question. The assistant now knows the answer, and *My tickets* shows the reply.
8. **Text menu:** do the same in the window, for example `1`, log in, `5` courses, `1` show everything.
9. **Restart** Campusly: everything is still there, read back from the `.txt` files.

| Campus assistant with its source | Admin: question tickets |
|---|---|
| ![Assistant](docs/images/assistant.jpg) | ![Tickets](docs/images/admin_tickets.jpg) |

## Where each requirement is
| Requirement | Where |
|---|---|
| Java backend, at least 10 classes | `src/`: 98 classes in 8 packages |
| GUI connected to the backend | `web/` calls `app.HttpApiServer`, see [Architecture](#architecture) |
| Text menu with `Scanner`, a menu for every role | `src/console`: `WelcomeMenu`, `StudentMenu`, `AdminMenu` and submenus |
| Plain arrays with a separate `int` counter, no Collections | every class in `src/manager`, e.g. `UserManager`: `User[] users`, `int userCount` |
| Search, add, delete, sort with loops | e.g. `PostManager` (bubble sort), `CourseManager` (selection and insertion sort) |
| Data in `.txt`, reloaded after a restart | `util.FileManager`; `load()` and `save()` of every manager |
| Generated report saved to a file | `manager.ReportGenerator` writes `data/report.txt` |
| Inheritance and polymorphism | abstract `User`, `Post`, `CalendarEntry`, `ResumeEntry`, `TextMenu`, `ApiHandler`; also `FaqEntry` > `GuideEntry` |
| Custom exceptions | `src/exception`, see [Custom exceptions](#custom-exceptions) |
| One AI class, `String ask(String prompt)`, `HttpURLConnection` | `ai.AIHelper`, the only class that contacts the internet |
| JSON with `String` methods | `util.JsonUtil`, `util.JsonBuilder` |
| Key from `config.txt`, not in the code | `util.Config`, `manager.ApiKeyManager` |
| `AIServiceException` with a fallback | caught in `CampusAssistant`, `StudyPlanner`, `ResumeBuilder`, `TeamFitAssistant` |
| Every AI reply shown is logged | `ai.AILogger` writes `data/ai_log.txt` |
| UN SDG | **SDG 4 Quality Education**, see below |

**SDG 4:** courses, attendance warnings, deadlines and an AI study planner help students stay in education and do well. The assistant gives every student,
including new and international ones, quick answers about studying at UM (target 4.3). Finding teammates by skill and building a résumé prepare students for work (target 4.4).

## Features and roles
| Feature | Student | Admin |
|---|---|---|
| Teammate finder | host, search, join, accept or reject, confirm, *Find my fit* (AI) | delete any team, verify competitions |
| Lost & found, second-hand market | post with photo, search, edit, close, delete own posts, contact the owner | delete any post |
| Spectrum courses | classes, attendance out of 13, deadlines, `.ics` import, AI study plan | |
| Calendar | activities, weekly repeats, overlaps, Google `.ics` import | |
| Résumé | edit, check, AI wording, Word file | |
| Campus assistant | ask, question tickets, history | answer tickets, edit the Campus FAQ, read the AI log |
| Contact form (Welcome page, no account needed) | send a message | read, mark as done, delete |
| Accounts | sign up, profile, password, own AI key | list, unlock and delete users, overview, report |

The text menu has all of this except photos, the Word file, key entry and Google import.

## Main business rules
- One account per email, confirmed with a 6-digit code (simulated email). Three wrong passwords lock an account until the Admin unlocks it (kept after a restart).
- After sign-up the student goes straight to the main screen. Until the profile is complete, a **Complete profile** button at the top right shows how much is done.
- A complete profile (name, student ID, skills, availability) is needed to host or join a team.
- A deleted account's user ID is never given to a new account (`retired_ids.txt`), so nobody can see an old account's private data.
- When a txt file cannot be written, nothing is half saved: `SaveFailedException` is shown and Java reads the files again.
- Nobody can join their own, a full or a closed team, or send a second request. Only the host accepts, rejects and confirms.
- Students change only their own posts; the Admin can delete any post. Prices must be a number above RM 0 and at most RM 100000 (an invalid price changes nothing in the post). Photos: JPG or PNG, at most 5 MB.
- Every course has 13 classes; attendance below 80% is a warning. Two classes of one student cannot overlap.
- Other people see a calendar entry only as "Busy", unless it is public. Student IDs are never shown to other students.
- At most 5 open question tickets per student, and the same open question only once. AI input: 1 to 300 characters, no blocked words.

## How the AI feature works
1. `PromptGuard` checks the question.
2. Java collects Campusly's own data (teams, items, deadlines) and searches the Campus FAQ and **310 built-in questions** for the six best matches. "The hackathon" means the WIX1002 FOP Hackathon, unless UMHackathon is named.
   Rare words count more. Chinese and Malay words are supported.
3. `AIHelper` sends fixed instructions, the matches and the question to ILMU. The reply must start with a tag:
   - `[FAQ 12]` the answer comes from the given information; the page shows the question numbers,
   - `[GENERAL]` general knowledge (study tips, programming); the page says so,
   - `[TICKET]` a UM fact that is not stored: nothing is invented, the student can send a question ticket.
4. The Admin answers the ticket and can add the answer to the Campus FAQ, so the assistant knows it next time.
5. No key, no internet or an AI error: `AIServiceException` is caught and the best saved answer is shown.

AI also writes the study plan, explains team fit (Java calculates the score) and improves résumé sentences. Emails, student IDs and passwords are never put in a prompt by Java.

## Custom exceptions
All extend `CampuslyException`. The website shows them in red and the text menu as `[Name] message`.

| Exception | How to see it |
|---|---|
| `InvalidInputException` | attendance `14`, an empty question, a date like `31-12` |
| `LoginFailedException` | log in with a wrong password |
| `DuplicateAccountException` | sign up with `ali@siswa.um.edu.my` |
| `NotFoundException` | open `http://localhost:8080/#/lost/P9999` |
| `UnauthorizedException` | text menu: lost & found > delete a post of someone else, e.g. `P0006` as Ali |
| `ScheduleConflictException` | add a class at the same time as another class |
| `NoInfoFoundException` | ask *What time does the cafeteria in block Z close?* |
| `TicketLimitException` | send a sixth open question ticket |
| `ArrayFullException` | add more than 100 Campus FAQ entries (done in `BackendTest`) |
| `AIServiceException` | ask without a key or without internet: caught, a fallback appears |
| `AILimitExceededException` | set `AI_DAILY_LIMIT=1` and use the AI twice |
| `SaveFailedException` | make `data/courses.txt` read-only, then change an attendance: the error appears, Java reloads the files and the old number stays |

## Architecture
```
website   web/app.js --fetch /api/<group>/<action>--> app.HttpApiServer --> api.*Api (ApiHandler) --+
                                                                                                    +--> manager.* --> util.FileManager --> data/*.txt
text menu console.WelcomeMenu --> StudentMenu / AdminMenu ... (TextMenu) ---------------------------+
```
Both call the same managers, so every rule is written once. A lock in `ServiceHub` lets only one of them use the managers at a time.
The server uses only the JDK (`com.sun.net.httpserver`). Errors go to the page as `{"ok":false,"type":"InvalidInputException","error":"..."}`.

| Package | What is inside |
|---|---|
| `model` (32) | `User` → `Student`, `Admin`; `Post` → `TeamPost`, `LostFoundPost`, `SecondHandPost`; `CalendarEntry` → `PersonalActivity`, `TeamActivity`, `GoogleActivity`, `DeadlineEntry`, `ClassEntry`; `ResumeEntry` → `EducationEntry`, `ExperienceEntry`, `ProjectEntry`, `SkillGroup`; `FaqEntry` → `GuideEntry`; `QuestionWords`, `Ticket`, `ContactMessage`, `Event`, `JoinRequest`, `Resume`, `Course`, `ClassSession`, `Assignment`, `ChatMessage`, `TeamFit`, `AIResult` |
| `manager` (17) | `UserManager`, `PostManager`, `TeamManager`, `EventManager`, `CalendarManager`, `AvailabilityCalculator`, `CourseManager`, `ResumeManager`, `FaqManager`, `TicketManager`, `ContactManager`, `ChatHistoryManager`, `PhotoManager`, `GoogleCalendarService`, `ApiKeyManager`, `OtpService`, `ReportGenerator` |
| `ai` (7) | `AIHelper`, `PromptGuard`, `AILogger`, `CampusAssistant`, `ResumeBuilder`, `StudyPlanner`, `TeamFitAssistant` |
| `api` (9) | `ApiHandler` → `AuthApi`, `TeamApi`, `PostApi`, `StudyApi`, `HomeApi`, `AdminApi`; `ApiRequest`, `SessionManager` |
| `console` (11) | `TextMenu` → `WelcomeMenu`, `StudentMenu`, `TeamMenu`, `PostMenu`, `CourseMenu`, `CalendarMenu`, `ResumeMenu`, `ProfileMenu`, `AdminMenu`; `Console` |
| `exception` (13) | `CampuslyException` and the 12 exceptions above |
| `util` (6) | `FileManager`, `TextUtil`, `Config`, `JsonUtil`, `JsonBuilder`, `IcsReader` |
| `app` (3) | `Main`, `ServiceHub`, `HttpApiServer` |

## Data files
In `data/`, UTF-8. Fields are separated by `|`. Inside a field, `|` is saved as `\p`, a new line as `\n` and `\` as `\\`. Lines starting with `#` are comments.

| File | Format |
|---|---|
| `campus_guide.txt` | `number\|section\|question\|answer` (310 built-in questions, read only) |
| `messages.txt` | `id\|date\|name\|email\|topic\|message\|NEW/DONE` (contact form) |
| `locks.txt` | `userId\|number of wrong passwords` |
| `retired_ids.txt` | one user ID per line; every ID ever assigned, so a deleted account's ID is never given to a new account (private data can never leak this way) |
| `tickets.txt` | `id\|userId\|question\|status\|created\|answer\|answeredOn` |
| `users.txt` | `ROLE\|userId\|studentId\|name\|email\|password\|university\|faculty\|courseYear\|skills\|availability\|experience\|honours` |
| `posts.txt` (team) | `TEAM\|id\|ownerId\|name\|description\|OPEN/FORMED/CLOSED\|date\|category\|eventId\|skills\|availability\|maxMembers\|members` |
| `posts.txt` (lost/found) | `LOST or FOUND\|id\|ownerId\|title\|description\|OPEN/RETURNED\|date\|category\|location\|dateFound\|photo` |
| `posts.txt` (sale) | `SALE\|id\|ownerId\|title\|description\|AVAILABLE/SOLD\|date\|price\|condition\|category\|pickupLocation\|photo` |
| `join_requests.txt` | `id\|teamId\|userId\|message\|PENDING/ACCEPTED/REJECTED\|date` |
| `events.txt` | `id\|name\|date\|organiser\|details\|link\|VERIFIED/UNVERIFIED\|createdBy` |
| `calendar.txt` | `id\|ownerId\|PERSONAL/TEAM/GOOGLE\|title\|date\|start\|end\|PUBLIC/BUSY\|teamId\|NONE/WEEKLY\|repeatUntil` |
| `courses.txt` | `userId\|code\|name\|attended\|total` |
| `assignments.txt` | `id\|userId\|courseCode\|title\|YYYY-MM-DD\|DONE/NOT_DONE` |
| `resumes.txt` | `userId\|fullName\|email\|phone\|location\|linkedin\|website\|updatedAt` (Harvard résumé header) |
| `resume_entries.txt` | `userId\|EDU/EXP/PROJ/SKILL\|a\|b\|c\|d\|start\|end\|bullets` |
| `classes.txt` | `id\|userId\|courseCode\|LECTURE/TUTORIAL/LAB/OTHER\|MON..SUN\|start\|end\|location\|ONLINE/OFFLINE` (weekly timetable) |
| `chat_history.txt` | `userId\|time\|USER/AI\|text\|note` |
| `campus_info.txt` | `keyword1,keyword2\|answer` |
| `banned_words.txt` | one word or phrase per line |
| `ai_log.txt` | `yyyy-MM-dd HH:mm:ss\|userId\|feature\|reply` |
| `../config.txt` | `KEY=value`; keys entered on the website: `USER_KEY_<userId>=key` (private, never submit) |
| `report.txt` | free text, made by the Admin |
| `spectrum_import.txt` | sample lines for the Spectrum import |

Other files: `uploads/` (photos; `posts.txt` keeps the file name), `output/otp_outbox.txt` (simulated emails), `output/resume_<id>.txt` (text copy of a saved résumé).

## Tests
`test/BackendTest.java` runs **161 checks** of the rules, the exceptions and the reload after a restart. It changes the data files, so run it in a **copy** of this folder:
```
javac -d out -sourcepath "src;test" test/BackendTest.java      (Mac / Linux: "src:test")
java -cp out BackendTest
```
The last line must be `RESULT: 161 passed, 0 failed`.

## Troubleshooting
| Problem | What to do |
|---|---|
| `javac` is not recognized | Install a JDK 17 or newer and open a new window |
| `Address already in use` | Campusly is already running. Close the other window, or put `PORT=8081` in `config.txt` and open http://localhost:8081 |
| "Please run Campusly from the project folder" | Start it from the folder that contains `data` and `web` (in an IDE: set the working directory) |
| The page looks old after an update | Press Ctrl + F5 |
| "the API key was not accepted" / "no credit left" | Check the key at console.ilmu.ai; everything else keeps working |
| An account is locked | Log in as Admin > Users > Unlock |
| No 3D background | The browser has no WebGL; all functions still work |

## Known limits
- Passwords and API keys are stored as plain text on the computer that runs Campusly. Emails are simulated.
- The 310 built-in questions were collected by the team. The WIX1002 FOP Hackathon answers were compared with hackathon.ilmu.ai and several UM answers were corrected; the other UM answers are not all checked against the official pages.
- The Word file of a résumé is laid out in the browser from data that Java checks and saves.
- The prompt protection is basic and a determined user could get around it.
- Future work: hashed passwords, real email, direct Spectrum and Google Calendar synchronisation.

## Credits
- **Backend:** only the Java standard library.
- **Website:** React, Motion, three.js, docx (already built into `web/dist`), React Bits components, Accretion Disc by Originkit, Google Fonts.
- **AI:** ILMU by YTL AI Labs in the product; Claude Code was used as a coding assistant.

## Team
**Group 42, Team Name** · Lecturer: PROF. TS. DR. NOR BADRUL ANUAR BIN JUMA'AT · Video: ____________

| Name | Matric No. | Role | Main work |
|---|---|---|---|
| Tan Kai Xue | 24200742 | Leader, full-stack developer | application, text menu, AI, exceptions, Welcome and log in pages |
| Chew Sian Chern | 24213122 | Full-stack developer | accounts, teams, posts, calendar, résumé, tickets, contact, web API, Figma design and most web pages |
| Sim Jia Yi | 24222371 | Data engineer | txt files, question data and search, courses, imports, reports, tests |
