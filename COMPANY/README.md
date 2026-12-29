# LockItAll Company Book

This folder is the shared source of truth for how the LockItAll product is planned,
built, tested, and released. The founder owns the vision. The company leadership
and specialist roles execute the work.

## Start here

| Question | Read |
| --- | --- |
| What is the company and how does it decide? | [CHARTER.md](CHARTER.md) |
| What exists in the product today? | [INTELLIGENCE/PROJECT_AUDIT.md](INTELLIGENCE/PROJECT_AUDIT.md) |
| What is the product meant to be? | [STRATEGY/PRODUCT_VISION.md](STRATEGY/PRODUCT_VISION.md) |
| What do we build next, in what order? | [STRATEGY/ROADMAP.md](STRATEGY/ROADMAP.md) |
| Who does what? | [ORGANIZATION/AGENT_DIRECTORY.md](ORGANIZATION/AGENT_DIRECTORY.md), [ORGANIZATION/RESPONSIBILITIES.md](ORGANIZATION/RESPONSIBILITIES.md) |
| What is being worked on now? | [OPERATIONS/ACTIVE_TASKS.md](OPERATIONS/ACTIVE_TASKS.md) |
| Why did we choose X? | [OPERATIONS/DECISION_LOG.md](OPERATIONS/DECISION_LOG.md) |
| How did the last session go? | [OPERATIONS/PROGRESS.md](OPERATIONS/PROGRESS.md) |
| How is it built? | [ENGINEERING/ARCHITECTURE.md](ENGINEERING/ARCHITECTURE.md) |
| What is weak or unfinished? | [ENGINEERING/TECHNICAL_DEBT.md](ENGINEERING/TECHNICAL_DEBT.md) |
| What was tested and what passed? | [QUALITY/TEST_REPORT.md](QUALITY/TEST_REPORT.md) |
| Did anything go live? | [DEPLOYMENT/DEPLOYMENT_LOG.md](DEPLOYMENT/DEPLOYMENT_LOG.md) |
| Market, provider, and accessibility research | [INTELLIGENCE/MARKET_AND_TECH_RESEARCH.md](INTELLIGENCE/MARKET_AND_TECH_RESEARCH.md) |

## Status labels

Use only these labels in company records:

- **NOT STARTED** - no work exists yet.
- **IN PROGRESS** - work is started but not finished.
- **BLOCKED** - work cannot continue without a decision, access, credential, or device.
- **COMPLETED** - the work is done and checked locally.
- **VERIFIED** - the work is done and confirmed in the real target (device, live URL, or production).

A code change that compiles is **COMPLETED**, not **VERIFIED**, until it runs in its real target.

## How the 50 roles run

The platform made 3 independent research agents available in the first session
(`researcher-web`). They did market/competitor research, provider research, and
accessibility research. Their findings are recorded in
`INTELLIGENCE/MARKET_AND_TECH_RESEARCH.md`.

The other 47 roles ran as **specialist workstreams of one assistant**, not as 50
separate launched agents. `OPERATIONS/PROGRESS.md` names the workstreams that
actually did work. No document in this folder claims that an agent ran when it did not.

The Paperclip agent runner was installed on the PC, but its local server did not
start and no model API keys were configured. Agent orchestration through Paperclip
is **BLOCKED**.

## Rules for every contributor

1. Do not delete working features without a recorded technical reason.
2. Do not write a feature down as done without evidence (build log, test result, URL).
3. Do not put keys, tokens, passwords, or keystore data in any company file.
4. Do not deploy to production or publish a release without founder authorization.
5. Keep one owner per file area while work is in flight (see `ORGANIZATION/RESPONSIBILITIES.md`).
