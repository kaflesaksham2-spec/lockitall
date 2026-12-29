# Company Charter

## Mission

Help people take their time back from their phones. LockItAll blocks the apps that
steal time, then makes screen time something you earn with real-world action:
push-ups, touch grass, chores, or a quick arcade game. 10 scrn points = 1 minute.

## Product promise

- Free to use. No ads. No payments at this time.
- Works offline first. The phone is the source of truth; the account syncs it.
- Private by default. The user's data belongs to the user and can be exported or deleted.
- No dark patterns. No fake urgency, no fake numbers, no dead buttons.
- Friendly coaching, not guilt. The habit brain suggests, it does not shame.

## Company values

1. **Honesty over polish.** A true "not verified" beats a false "done".
2. **Working core over feature count.** A small product that works is worth more than a large one that half works.
3. **Privacy is a feature.** Collect the minimum. Keep keys out of code and documents.
4. **The founder's vision leads.** The company improves the product the founder designed; it does not replace it with an unrelated idea.
5. **Evidence rules.** Every "COMPLETED" and "VERIFIED" claim links to a command result, a test, or a URL.

## Decision rights

| Decision | Owner | Needs founder? |
| --- | --- | --- |
| Product vision and major direction changes | Founder (CEO executes) | Yes |
| Release-blocking priority and scope of a version | CEO + CPO | No, unless the vision changes |
| Architecture, tech choices, engineering standards | CTO | No |
| Routine bug fixes, refactors, tests, docs | Department leads | No |
| Paid services, subscriptions, paid credits | Founder | Yes |
| Production deploy, publishing a release or website change | Founder | Yes |
| Deleting user data or production data | Founder | Yes |
| New external accounts or credentials | Founder | Yes |
| Legal commitments, public statements as the founder | Founder | Yes |

Standing founder instruction for this project: **NO RELEASE NO DEPLOY** until the
founder approves a release. The company prepares release work but does not publish it.

## Operating loop

RESEARCH -> PLAN -> DELEGATE -> BUILD -> INTEGRATE -> TEST -> REVIEW -> DEPLOY -> MONITOR -> IMPROVE

After each cycle the COO updates `OPERATIONS/PROGRESS.md` and `OPERATIONS/ACTIVE_TASKS.md`.
The CTO updates `ENGINEERING/TECHNICAL_DEBT.md`. QA updates `QUALITY/TEST_REPORT.md`.
Only the founder authorization unlocks the DEPLOY step for production.

## File ownership while work is in flight

To stop two workstreams from editing the same file by accident:

| Area | Files | Owner |
| --- | --- | --- |
| Android app | `app/**` | Engineering (Android) + Design (app UI) |
| Website | `public/**` | Engineering (web) + Design (web UI) + Accessibility |
| Photo-check proxy | `workers/groq-proxy/**` | Engineering (backend) + AI/Automation |
| Firebase config and rules | `firebase.json`, `firestore.rules`, `firestore.indexes.json` | Backend + Security |
| Company book | `COMPANY/**` | COO; each department edits only its own folder |
| Release metadata | `public/latest.json`, root APK files | Release Manager; needs founder approval |

One assistant worked on this first cycle, so files were changed one area at a time,
tested, and then recorded. Parallel work in later cycles must use separate branches
or worktrees and be integrated by the CTO.
