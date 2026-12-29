# Responsibilities and Handoffs

## Department charters

| Department | Lead role | Owns | Must not |
| --- | --- | --- | --- |
| Executive | CEO (01) | Vision, priorities, final decisions, founder escalations | Override the founder |
| Operations | COO (02) | Task board, progress report, decision log, handoffs | Mark work VERIFIED without QA evidence |
| Technology | CTO (03) | Architecture, tech choices, code standards, integration | Change product vision |
| Product | CPO (04) | Backlog, requirements, feature scope, acceptance criteria | Ship a feature with dead buttons |
| Strategy | Chief Strategy Officer (05) | Market/competitor research, business options | Invent market numbers |
| Research & Intelligence | 06-10 | Evidence, audits, provider and user research | Present inference as fact |
| Design | Creative Director (16) | UI/UX, design system, accessibility, visual consistency | Add fake stats or generic filler sections |
| Engineering | Frontend/Backend Architects (21, 23) | App, website, worker, database, auth, APIs | Put keys in code or repo |
| AI & Automation | AI Architect (31) | Model choice, failover, prompts, safety of AI features | Let an AI reply bypass fail-closed rules |
| Quality & Security | QA Manager (36), Security (39) | Test reports, independent verification, secret and rule review | Weaken a test to make it pass |
| Business & Growth | Marketing (41), Growth (45) | Positioning, content, growth options | Publish or contact anyone without approval |
| Deployment & Operations | Deployment Manager (46), Release Manager (50) | Build readiness, deploy steps, release metadata, monitoring | Deploy or publish without founder approval |

## Task handoff format

Every delegated task must state:

1. **Task** - one sentence, one outcome.
2. **Context** - links to the relevant `COMPANY/` record and files.
3. **Deliverable** - files to create or change, and the check that proves it.
4. **Dependencies** - what must exist first (keys, device, approval).
5. **Done when** - acceptance criteria and the evidence required.
6. **Limits** - what must not change.

Completed work is handed to the COO for the task board and to QA for verification.
The CTO is the integration manager: no branch or worktree is integrated until QA signs off.

## File ownership (in-flight)

| Path | Write owner | Reviewers |
| --- | --- | --- |
| `app/src/main/java/com/lockitall/app/ui/**`, `res/**` | Design + Engineering (Android) | Accessibility, QA |
| `app/src/main/java/com/lockitall/app/data/**`, `service/**`, `widget/**`, `util/**` | Engineering (Android) | Security, QA |
| `app/src/test/**`, `app/src/androidTest/**` | QA | Code Review |
| `public/index.html`, `styles.css`, `app.js` | Frontend Developer | Accessibility, QA |
| `public/admin.*` | Frontend Developer | Security |
| `workers/groq-proxy/**` | Backend + AI Engineer | Security, QA |
| `firebase.json`, `firestore.rules`, `firestore.indexes.json` | Backend + Security | CTO |
| `COMPANY/**` | COO; departments edit only their folders | CEO |
| `public/latest.json`, APKs, release tags | Release Manager | Founder approval |

## Conflict rules

- Only one workstream writes an area at a time. If two need the same file, the COO
  splits the change or orders the work.
- Use a branch or git worktree per workstream when parallel work starts. Integrate
  through the CTO after tests pass.
- Never overwrite another owner's change. Re-read the file before editing.
- Secrets (`keystore.properties`, `*.jks`, `local.properties`, `google-services.json`,
  `.firebase/`) are never written into docs, tests, or commits.

## Escalation to the founder

Escalate only for: paid services or credits, irreversible data deletion, sensitive
accounts, production changes with real risk (release and deploy), legal commitments,
public statements as the founder, or a change to the core product vision.
