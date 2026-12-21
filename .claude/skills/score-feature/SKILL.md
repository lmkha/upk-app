---
name: score-feature
description: Evaluate and score a feature out of 10 from a Staff Android Engineer perspective across architecture, scalability, reliability, testability, UX/a11y/i18n, DX/docs, and observability (supports default full weighted mode and quick 6-axis mode). Use for "/score-feature <feature>", "/score-feature <feature> quick", "score the tutorial feature", or "evaluate feature scalability".
---

# Score a feature

Arguments: `<feature> [quick]` (e.g. `tutorial`, `settings`, `payment`, or `tutorial quick`).

Evaluate the target feature strictly as a **Staff Android Engineer** against production and clean-architecture standards. Reply in the language the user used to invoke the skill, keeping code identifiers, symbol names, and clickable file links exact.

## Pre-scoring requirements (mandatory)

1. **Read actual code first — never guess or infer unread files:**
   - Locate and read all relevant sources for `<feature>` across `feature/<feature>/domain`, `feature/<feature>/data`, `feature/<feature>/ui`, shared `core/*` contracts/UI primitives used by the feature, `:app` navigation/DI/analytics wiring, `build.gradle.kts` files, string resources, unit and instrumented tests (`src/test`, `src/androidTest`), CI workflows (`.github/workflows/`), and related docs/rules/skills (`docs/`, `.claude/rules/`, `.claude/skills/`).
2. **Evidence-based scoring only:**
   - Every score, strength, bottleneck, and recommendation must cite concrete file paths (with line numbers where helpful) and exact class/function/symbol names.
3. **Strict production calibration (out of 10):**
   - **9.0–10.0:** Exemplary production standard; scales smoothly with almost no technical bottlenecks.
   - **7.0–8.5:** Solid and stable, but still has boilerplate, edge-case gaps, or scaling limits.
   - **5.0–6.5:** Works today, but high coupling, hard to extend, or carries hidden reliability/bug risks.
   - **< 5.0:** Needs architectural redesign.

## Modes

### Full mode (default)

Score each of the **7 weighted dimensions** out of 10 and compute the weighted total:

1. **Architecture & Module Boundaries (20%)**: Adherence to `ui -> domain <- data`, separation of concerns, no business/feature leakage across modules, clean `:app` wiring vs shared runtime.
2. **Scalability & Extensibility (25%)**: How many files/modules must change when adding a new flow, screen, variant, or business condition; merge-conflict hotspots; compile-time safety; risk of forgetting wiring.
3. **Correctness, State & Concurrency (15%)**: Race conditions, coroutine cancellation (`CancellationException`), lifecycle, process death / configuration change restoration, error handling & DataStore/network resilience, state consistency.
4. **Testability & Test Quality (15%)**: Coverage of critical logic, quality of fakes/unit tests/UI tests, ability to test independently of heavy frameworks, whether tests actually execute on CI.
5. **UX, Accessibility & i18n (10%)**: Transitions, UI edge cases (scroll, system back, small/landscape screens), TalkBack/semantics/focus isolation, reduced motion, hardcoded strings vs `strings.xml`.
6. **Developer Experience (DX), Maintainability & Docs (10%)**: Amount of boilerplate per new unit of work, API/DSL ergonomics, previews, sync across code, `docs/`, `.claude/rules/`, and `.claude/skills/`.
7. **Observability, Performance & Security (5%)**: Analytics completeness, non-fatal crash/error reporting (`CrashReporter`), recomposition/memory/animation overhead, no sensitive data leaks.

#### Mandatory stress-test analysis

Assume the feature must scale 3–5x with the **3 hardest realistic scenarios** for that domain (for example: for `tutorial`, a flow spanning 3–4 modules, shared cross-screen state, and dynamic conditional steps/segments; for `auth`, adding a new auth method, concurrent token refresh, and forced logout; for `payment`, adding a new gateway, offline retry, and idempotency; for `settings`, adding 10 synced preferences, proto migration, and runtime locale/theme switching). Pinpoint exact files/symbols where friction, boilerplate, or bugs appear.

#### Required output sections (Full mode)

1. **Scoreboard table**: Criterion | Weight | Score (/10) | Concise rationale, plus the **Weighted overall score (/10)**.
2. **Standout strengths**: Design decisions worth preserving (with file/symbol citations).
3. **Stress-test analysis**: What breaks or degrades at 3–5x scale across the 3 scenarios.
4. **Limitations & Prioritized upgrade proposals** grouped by severity — `P0 - Risk/Bug`, `P1 - Scaling bottleneck`, `P2 - Polish/DX` — each listing:
   - Concrete issue + file/symbol
   - Recommended improvement
   - Estimated effort (`Low` / `Medium` / `High`)
5. **Projected scores**: Score per criterion and weighted overall score if all proposed improvements are completed.

### Quick mode (`quick` argument or user asks for a short/quick review)

Score **6 equal-weight dimensions** out of 10 and report their average:

1. **Architecture & Modularity**
2. **Scalability** (extending with new flows/screens/conditions)
3. **Reliability** (state, concurrency, lifecycle, edge cases)
4. **Testability & Test coverage**
5. **UX / A11y / i18n**
6. **DX & Maintainability** (boilerplate, onboarding ergonomics)

#### Required output sections (Quick mode)

1. **Scoreboard table + Average overall score (/10)**.
2. **(a) Strengths**: What is done well (with file/symbol citations).
3. **(b) Biggest bottlenecks at 5x scale**: Concrete pain points and risks.
4. **(c) Top 5 improvements to reach 9.5+/10** with a **Projected scores** table showing before vs. after.
