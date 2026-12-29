# Product Vision

## One sentence

LockItAll is the free Android blocker that turns screen time into something you earn:
lock the apps that steal your time, earn scrn points with real-world actions or a quick
game, and convert 10 scrn points into 1 minute.

## The loop we protect

```
LOCK  ->  EARN (habit or arcade)  ->  CONVERT (10 points = 1 minute)  ->  SPEND  ->  REPEAT
```

Every feature must make one of these five steps clearer, easier, or more trustworthy.

## Who we serve

- **Primary:** Android users (8.0+) who lose time to short-video, social, and game apps and
  want a positive reason to put the phone down, not only a wall.
- **Secondary:** the single owner/admin who needs a simple read-only view of installs and
  usage to keep the service healthy.

## What the product should feel like

- **Phone app (current direction):** light, friendly, Duolingo-style UI - white panels,
  green buttons with a pressed lip, blue active tab, orange streak flame, clear 2 dp
  borders, 16 dp corners. Loki is a supportive coach, never a guilt machine.
- **Website (current direction):** dark arcade poster look - amber on near-black, Barlow
  Condensed display type, mono labels, the 3D word stage and 14-beat journey. It should
  feel like a game cabinet that explains the product in one scroll.
- **Tone:** short, plain English. "Earn, convert, repeat." No hype, no fake statistics.

## Product principles

1. **No dead ends.** Every button works or is clearly disabled with a reason.
2. **Show the rate.** The 10 points = 1 minute rule is always one glance away.
3. **Earned, not bought.** No ads, no paying to skip the work.
4. **Local-first.** Data lives on the phone first; sync is a backup, not a dependency.
5. **Quiet by default.** Reminders nudge; they never spam. 08:00-22:00, every 2 hours, off in one tap.
6. **Safe proof.** Photo checks fail closed. If AI cannot answer, on-device labels decide.
   Keys never ship in the app.
7. **One admin, read-only.** The admin dashboard reads; it cannot change anyone's points.

## What we will not do (without a founder decision)

- Turn the app into a paid subscription service or add ads.
- Add a social feed, rankings, or public profiles.
- Collect location, contacts, or microphone data.
- Replace the founder's loop with a different product category.
- Publish or deploy to production without the founder's approval.

## Assumptions made in this session (documented, not hidden)

- The light app redesign and LockItUp habit brain in the uncommitted tree are the
  intended v1.8 direction. The company keeps them and prepares release hygiene around them.
- The website keeps its dark theme and stays on v1.7 until v1.8 is actually released.
- The photo-check proxy should stay a thin, key-holding guard with provider failover;
  the app contract (`POST`, Firebase Bearer token, OpenAI chat-completions shape) does not change.
