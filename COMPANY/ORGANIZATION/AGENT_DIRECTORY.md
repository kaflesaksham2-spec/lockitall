# Agent Directory - 50 Specialist Roles

How roles actually ran in the first session (2026-12-29):

- **Independent agents launched:** 3 (`researcher-web`): Market/Competitor Research,
  AI Provider Research, Accessibility Review. Their output is in
  `INTELLIGENCE/MARKET_AND_TECH_RESEARCH.md`.
- **Specialist workstreams of one assistant:** all other work listed as "ran" below.
  One assistant did each workstream in order, with tests after each change.
- **Not activated:** no task needed it in this session, or it was blocked.
- Paperclip (third-party agent runner) is **not** part of LockItAll and its server did not
  start. It did not run any role.

Columns: # | Role | Department | This session | Status

## Executive leadership

| # | Role | This session | Status |
| --- | --- | --- | --- |
| 01 | CEO / Chief Executive Officer | Set priorities: fix AI single point of failure, add real tests, fix hero accessibility, keep release/deploy behind founder approval; wrote vision/roadmap direction | COMPLETED |
| 02 | COO / Chief Operating Officer | Created company book, task board, decision log, progress report; defined file ownership | COMPLETED |
| 03 | CTO / Chief Technology Officer | Audited architecture; chose server-side provider failover; reviewed build/test evidence | COMPLETED |
| 04 | CPO / Chief Product Officer | Confirmed loop focus (lock-earn-convert-spend-repeat); rejected new half-built features | COMPLETED |
| 05 | Chief Strategy Officer | Reviewed market research; set differentiation and monetization options | COMPLETED |

## Research and intelligence

| # | Role | This session | Status |
| --- | --- | --- | --- |
| 06 | Market Research Agent | Independent `researcher-web` agent: market, pricing, positioning (Part A) | COMPLETED |
| 07 | Competitor Analysis Agent | Same independent agent: 8 competitors, gaps, risks (Part A) | COMPLETED |
| 08 | User Research Agent | Read app flow, rules, and README to describe real users; no external user interviews done | COMPLETED (desk research only) |
| 09 | Business Intelligence Agent | Project audit from repository evidence (Part A of `PROJECT_AUDIT.md`) | COMPLETED |
| 10 | Technical Research Agent | Independent `researcher-web` agent: provider endpoints and formats (Part B) | COMPLETED |

## Product

| # | Role | This session | Status |
| --- | --- | --- | --- |
| 11 | Product Manager Agent | Prioritized backlog; confirmed 10 points = 1 minute stays the single rate | COMPLETED |
| 12 | Product Owner Agent | Kept v1.8 scope: light theme, habit brain, widget, reliable photo check | COMPLETED |
| 13 | Requirements Analyst Agent | Turned audit findings into 12 concrete requirements | COMPLETED |
| 14 | Feature Planning Agent | Split roadmap into v1.8 / v1.9 / v2.0 items | COMPLETED |
| 15 | Product Documentation Agent | Wrote product vision and audit; README/DESIGN refresh is queued | IN PROGRESS |

## Design

| # | Role | This session | Status |
| --- | --- | --- | --- |
| 16 | Creative Director Agent | Protected the dark arcade website identity and the friendly light app identity | COMPLETED |
| 17 | UI Designer Agent | Light app theme + components were built in an earlier session; reviewed for consistency here | COMPLETED (carried over) |
| 18 | UX Designer Agent | Reviewed hero loop, beat controls, and journey behavior | COMPLETED |
| 19 | Design Systems Agent | Documented existing tokens; noted `DESIGN.md` is stale for the light app | COMPLETED (audit) |
| 20 | Accessibility Specialist Agent | Independent `researcher-web` agent: top 10 risks and fixes (Part C); findings applied to hero stage | COMPLETED |

## Engineering

| # | Role | This session | Status |
| --- | --- | --- | --- |
| 21 | Frontend Architect Agent | Website structure reviewed: static HTML/CSS/JS, no build step | COMPLETED |
| 22 | Frontend Developer Agent | Hero pause/play, 36 px beat targets, arrow-key navigation, live beat message | COMPLETED (local) |
| 23 | Backend Architect Agent | Designed Gemini -> Groq -> Cerebras -> OpenRouter chain; one OpenAI-shaped contract | COMPLETED |
| 24 | Backend Developer Agent | Implemented failover in `workers/groq-proxy/src/index.js`; updated `wrangler.toml` | COMPLETED (local) |
| 25 | Full-Stack Developer Agent | Checked app <-> proxy contract (`PhotoCheck.kt`) is unchanged by failover | COMPLETED |
| 26 | Database Engineer Agent | Reviewed Firestore layout and 229-line rules; no schema change needed | COMPLETED (audit) |
| 27 | API Integration Agent | Added Gemini request builder + response normalizer; OpenAI-compatible calls for the rest | COMPLETED |
| 28 | Authentication Engineer Agent | Verified worker still checks Firebase ID token, audience, expiry; CORS preflight added | COMPLETED |
| 29 | Infrastructure Engineer Agent | Inspected Firebase project, Hosting headers/CSP, Worker config; no changes made | COMPLETED (audit) |
| 30 | DevOps Engineer Agent | No CI exists; CI workflow drafted as roadmap item 2.5 | BLOCKED (not implemented) |

## AI and automation

| # | Role | This session | Status |
| --- | --- | --- | --- |
| 31 | AI Architect Agent | Chose server-side failover, 12 s per provider, skip missing keys, fail closed | COMPLETED |
| 32 | AI Engineer Agent | Implemented provider calls; independent agent verified endpoint formats | COMPLETED (local) |
| 33 | Automation Engineer Agent | Paperclip install/onboarding attempt (server stalls, no keys); runner is external and unused | BLOCKED |
| 34 | Data Engineer Agent | Confirmed scrn points are integer `tokens`; 10 tokens = 1 minute; no analytics pipeline needed | COMPLETED (audit) |
| 35 | Agent Workflow Engineer Agent | Set coordination rules, ownership table, and handoff format in company docs | COMPLETED |

## Quality and security

| # | Role | This session | Status |
| --- | --- | --- | --- |
| 36 | QA Manager Agent | Wrote test report, separated tested vs untested, tracked device gap | COMPLETED |
| 37 | Functional Testing Agent | Ran worker tests (12) and Android JVM tests (6); UI flow test blocked without device | BLOCKED (device) |
| 38 | Performance Testing Agent | Not run; no baseline measurements exist. Notes: 4 x 12 s worst case vs 35 s client timeout | NOT STARTED |
| 39 | Security Engineer Agent | Checked key handling, token verification, rate limit, model allowlist, CSP, no secrets written to docs | COMPLETED |
| 40 | Code Review Agent | Reviewed changed files; found test expectation error (fixed) and model-id uncertainty (documented) | COMPLETED |

## Business and growth

| # | Role | This session | Status |
| --- | --- | --- | --- |
| 41 | Marketing Strategist Agent | Market findings reviewed; positioning "earn your screen time" kept | COMPLETED (research) |
| 42 | Branding Agent | Confirmed Loki + 10-point rule + no-guilt tone as brand anchors | COMPLETED (research) |
| 43 | SEO Specialist Agent | Not activated; site already has canonical, OG/Twitter tags, JSON-LD, manifest | NOT STARTED |
| 44 | Content Creator Agent | Wrote company documents and release-facing notes | COMPLETED |
| 45 | Growth Strategist Agent | Listed supporter tips / optional packs as founder decisions only | COMPLETED (options only) |

## Deployment and operations

| # | Role | This session | Status |
| --- | --- | --- | --- |
| 46 | Deployment Manager Agent | Checked Firebase CLI login and project; prepared deploy steps; did not deploy (founder gate) | BLOCKED (founder approval) |
| 47 | Cloud Infrastructure Agent | Verified Hosting config, Worker bindings; Worker deploy not run | BLOCKED (Cloudflare login + secrets) |
| 48 | Monitoring and Reliability Agent | No monitoring exists; failover is the first reliability control. Uptime/logging is a follow-up | NOT STARTED |
| 49 | Customer Experience Agent | Reviewed app copy, reminders, empty/error states from code; no live user feedback available | COMPLETED (desk review) |
| 50 | Documentation and Release Manager Agent | Kept `latest.json` at v1.7; documented v1.8 release steps and gate; no release published | BLOCKED (founder approval) |
