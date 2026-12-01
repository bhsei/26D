# Design Review Form - Team D review of Team B

| | |
|---|---|
| **Reviewer** | Team D |
| **Reviewed** | Team B (The Outliers, Context-aware AAC Board) |
| **Document** | Software Architecture Document (bhsei/26B, `docs/design/SAD_v1.0.md`) |
| **Version** | 1.0 (26 Nov 2026) |
| **Date** | 2026-12-01 |
| **Reviewers** | Alfonso (§3.3 module and layers view, §3.6 AI provider view, §4 relations among views) |
| **Severity scale** | Minor / General / Moderate (to confirm with the statistics form) |

Criteria: the same as in our internal reviews #63 to #69 (every use case designed, same names in every view, decisions with reasons, error cases designed, traceability, readable diagrams). Each finding below is posted as **one comment** in the Issue `Team D review of Team B - SAD v1.0 - Issue List` in bhsei/26B. The numbers are provisional: the consolidator numbers the merged list.

## Findings

| # | Location | Type | Severity | Finding | Recommendation | Reviewer |
|---|---|---|---|---|---|---|
| 1 | §3.6 status and Table 23; §3.3.2, edge "Planned: select by AI_PROVIDER" | Missing | Moderate | The main function of the product, real suggestions from a model, is not designed for the backend: `create_app` always builds `MockProvider`, `AI_PROVIDER` accepts only `mock` and is not read (INC-17), and the chain runs only from the command line. The SAD does not say how the backend will choose the provider, which order it uses by default, or what happens at start-up when no vendor key is set (today `from_order` raises an error and does not fall back to the mock). | Design the target configuration: values of `AI_PROVIDER`, default order (D-03), start-up behaviour without keys, and the condition for moving the chain from Prototype to Built. | Alfonso |
| 2 | Table 1 (Prototype baseline), Table 23 "Prototype (working copy)", INC-35 | Traceability | General | Part of the AI code described in §3.6 is a working copy that is not committed, so a reviewer or a developer cannot check the classes and limits of Figure 17 and Table 26 (20 s deadline, 10 s per attempt, lock). The committed version on `main` is different (60 s, no limit per attempt). | Commit the prototype (a branch is enough) and give its commit in Table 1, or describe only what is committed. | Alfonso |
| 3 | §3.6.1, Table 25, and §4.2 REQ-SEC-007 | Missing | Moderate | The intention text and the photo are sent to free-tier vendors that may use them for training, and to vendors outside China (cross-border transfer), but REQ-SEC-007 (consent and retention) has no element in Table 32 ("—", Planned). The trust boundary is drawn, but nothing in the design asks for consent or limits which vendors may receive the data. | Add the consent element (screen and stored decision) to §3.1 and §3.4, and a rule in §3.6.5 that only vendors without training on inputs can be in the order until consent exists. | Alfonso |
| 4 | Table 25 (model answer, attempt outcomes), REQ-ML-006, INC-04, INC-33 | Traceability | General | With the chain, `provider` stores "chain" and not the model, and the attempt outcomes stay only in memory. So it is not possible to know which model produced a stored sentence, or why a request ended in 503, and REQ-ML-006 is not met. | Store the model ID and `PROMPT_VERSION` with each suggestion, and write the attempt outcomes to a log without user data. | Alfonso |
| 5 | §3.6, Table 26 and A3, with REQ-REL-002 and REQ-PERF-001 (INC-06) | Inconsistency | General | The chain uses a 20 s deadline and 10 s per attempt, but REQ-PERF-001 asks for 10 s at p95. The SAD records the gap as INC-06 but does not decide whether the design or the requirement changes, so the design is knowingly out of the requirement. | Decide D-02: either a deadline that keeps p95 under 10 s (for example one attempt plus a short fallback), or a change request for the requirement. | Alfonso |
| 6 | §3.3.1, `static/login.html` and Table 16; §4.2 REQ-SEC-005 | Inconsistency | Moderate | On `main` the sign-in page only opens `/app` and nothing is checked; authentication, sessions and request ownership exist only on the unmerged branch `refactor-backend`. The SAD v1.0 describes both, so it is not clear whether the design baseline has access control or not. | Say which baseline v1.0 designs. If it is the branch, merge it before the review answers; if it is `main`, mark REQ-SEC-005 as not covered and remove the login page from the built elements. | Alfonso |
| 7 | §3.3.3, Figure 17, class `ModelAdapter` | Notation | Minor | `ModelAdapter` is drawn as a class with a method, but Table 17 says it is "not a type in the code"; the diagram shows a type that does not exist. | Draw it as an interface or a note ("common method of the adapters"), or add the type to the code. | Alfonso |
