# Market, Provider, and Accessibility Research

Date: 2026-12-29. Performed by **3 independent research agents** (`researcher-web`):
Market Research / Competitor Analysis, Technical Research / AI Architect, and
Accessibility Specialist / UX Designer. Findings are reproduced here with the agents'
own verified/unverified notes. No figures were invented by the company.

## A. Market and competitors

### Competitors (facts from vendor pages; weaknesses are inference)

| App | Verified facts | Likely gap |
| --- | --- | --- |
| Opal | Free Android plan has 3 rules; Pro adds unlimited rules and Hard Mode. US web prices $99.99/yr, $19.99/mo, $399 lifetime. [Android](https://opalapp.com/android) [Pricing](https://opalapp.com/pricing) | Controls access; no real-world action required to earn time |
| one sec | Free tier 1 app; Pro unlimited. US store: $3.99/mo, $19.99/yr, $99.99 lifetime. [Android](https://one-sec.app/android) [Store](https://web.one-sec.app/store) | Pause friction, not earning through activity |
| Forest | Free focus timer with virtual tree; Google Play lists ads and in-app purchases; Plus is a subscription. [Site](https://www.forestapp.cc/) [Play](https://play.google.com/store/apps/details?id=cc.forestapp) | Rewards staying off the phone, not doing real tasks |
| StayFree | Free download with app/site blocking, schedules, limits, usage stats. Current Android pricing not verified. [Site](https://stayfreeapps.com/) | Breadth and analytics, no action-for-time loop |
| AppBlock | Schedules, Quick Block, Strict Mode, allowlist; free and Premium tiers. [Android](https://appblock.app/android) [Plans](https://appblock.app/premium) | Configurable blocking, no prominent earn loop |
| Jomo (adjacent) | Chores/tasks earn app time; free, $29.99/yr, $99.99 one-time. **Android version not verified.** [Features](http://jomo.so/features) [Pricing](http://jomo.so/pricing) | Closest concept; Android presence unconfirmed |
| ScreenZen | Donation-supported; pauses, limits, schedules, prompts. [Site](https://screenzen.co/) [Play](https://play.google.com/store/apps/details?id=com.screenzen) | Mindful friction, not offline-activity rewards |
| Habitica (indirect) | Habit RPG with free and paid tiers; not an app blocker. [Features](https://habitica.com/static/features) | Different category |

### Differentiation LockItAll can credibly own (inference, not proven moat)

1. Camera-counted push-ups that award screen time.
2. Photo-verified real-world tasks ("touch grass", chores) as unlock actions.
3. An arcade as an alternative earning path when a habit is not possible.
4. A single visible rate: 10 scrn points = 1 minute.
5. The combination of blocking + earning + simple conversion, free and ad-free.

### Monetization options (recommendations, not market facts)

1. Optional one-time supporter tips.
2. A supporter upgrade with cosmetic themes or expanded stats, core blocking stays free.
3. Optional paid habit/arcade packs. Avoid ads if trust and focus are the brand.

### Risks (inference)

- Camera verification raises privacy, accuracy, and accessibility concerns.
- Earning screen time could normalize use instead of reducing it; habits must stay central.
- Android battery/permission differences can make blocking unreliable across phones.

## B. AI provider failover research (for `workers/groq-proxy`)

Worker secrets: `GEMINI_API_KEY`, `GROQ_API_KEY`, `CEREBRAS_API_KEY`, `OPENROUTER_API_KEY`.
A provider is skipped when its key is absent. Endpoints and formats:

| Provider | Endpoint and auth | Vision request shape |
| --- | --- | --- |
| Gemini | `POST https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent`, header `x-goog-api-key` | `contents:[{parts:[{text},{inline_data:{mime_type,data}}]}]`, base64 only (strip data-URL prefix) |
| Groq | `POST https://api.groq.com/openai/v1/chat/completions`, `Authorization: Bearer` | OpenAI `messages` with `image_url` data URL |
| Cerebras | `POST https://api.cerebras.ai/v1/chat/completions`, `Authorization: Bearer` | OpenAI `messages` with `image_url`; free trial is credit/time limited |
| OpenRouter | `POST https://openrouter.ai/api/v1/chat/completions`, `Authorization: Bearer` | OpenAI `messages` with `image_url`; free vision models exist |

Normalize to OpenAI `choices[0].message.content` (Gemini text is joined from
`candidates[0].content.parts[].text`).

**Agent caveat kept on record:** the agent returned example late-2026 model ids
(`gemini-3.8-flash`, `qwen/qwen3.8-27b`, `inkling-2-small`, `google/gemma-4-...`).
The company could **not verify** these ids against a live account during this session.
They are therefore stored as editable `[vars]` in `wrangler.toml`, not trusted as facts.
Before production use, check each provider console and set the right model id, or leave
the var empty to skip that provider.

Timeout note: 4 providers x 12 s can reach 48 s; the Android client read timeout is 35 s,
so the proxy tries in order and returns the first success. A Worker-wide deadline is a
known follow-up (see `ENGINEERING/TECHNICAL_DEBT.md`).

## C. Website accessibility and UX research

The agent reviewed the design description (not the live DOM). Top risks and fixes:

1. **Focus order under sticky header** - keep tab order logical and focused controls visible.
2. **Autoplay and scroll-scrub motion** - respect `prefers-reduced-motion` and add a pause/stop control for autoplay; keep journey text readable without animation.
3. **Contrast** - `#FFB31A` on `#0E0F0B` is about 10.7:1 (passes 4.5:1); check muted text and control borders separately.
4. **Heading outline** - one H1, no skipped levels; style with CSS only.
5. **Beat controls** - native buttons with names, visible focus, selected state; keyboard operable.
6. **SVGs** - decorative ones `aria-hidden="true"`; informative graphics need a text equivalent.
7. **Skip link** - first focusable item, visible on focus.
8. **Rapid word changes** - do not live-announce autoplay; announce only user-chosen beats.
9. **Tap targets** - at least 24x24 CSS px, larger for touch.
10. **Text zoom** - support 200% text zoom and 320 px reflow without clipping.

What the company changed from this list in this session: hero autoplay got a Pause/Play
control (hidden for reduced-motion users), beat tap targets grew from 24 px to 36 px,
Left/Right/Home/End arrow keys move between beat buttons, a hidden polite live region
announces only a beat the user picks, and beat focus rings are visible. Skip link,
`aria-hidden` on decorative SVGs, heading order, and the reduced-motion CSS block were
already present and were left unchanged. Items 1, 3, and 10 need a manual browser pass
(tracked in `ENGINEERING/TECHNICAL_DEBT.md`).
