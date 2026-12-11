# Reference knowledge corpus (definition)

Status: **defined at a high level on 2026-10-26; nothing is built.** This document says what the corpus is for, what it
contains and what it must never contain. It deliberately does **not** choose a vector database, an embedding model, an
ingestion pipeline, a chunking strategy or a retrieval framework: those are decisions for the RAG phase (Release 5) and are
recorded in ADR-0014 when it is written. Backlog: [B-045](../backlog.md) (this definition), B-046 to B-048 (the RAG work).
Items marked ⚠️ are assumptions for the owner to confirm; (!) marks something to verify.

## Purpose

Give the AI-generated **follow-up plan** feature ([Release 4](../roadmap.md), backlog B-036 to B-044) retrieved reference
material with **source citations**, so that a plan can say where its guidance comes from and can say "insufficient
evidence" when the corpus does not cover a question (B-047). Plans are drafted by the model, reviewed and approved by a
clinician, and never finalized automatically. The corpus makes the draft grounded; it does not make it authoritative.

Release timing: follow-up plans are built in Release 4 without retrieval; retrieval and citations arrive in Release 5
(B-046, B-047). The definition is written now so the corpus can be authored in parallel with Release 4 without changing the
scope or timeline of either release.

## What the corpus contains

A small, curated collection of **about 10 to 20 reference documents** (⚠️ the count is a target, not a limit that justifies
padding) on:

| Theme | Examples of what a document covers |
|---|---|
| Follow-up care | What a follow-up visit checks and when it is usually scheduled after common procedures |
| Recovery guidance | Typical recovery periods, activity restriction, wound and incision care, medication handling, diet changes |
| Monitoring | Signs an owner should watch for, signs that need a call or an urgent visit, what to record between visits |
| Clinic procedures | Staff how-tos: how the clinic records and communicates follow-up, reminder rules, escalation steps |

Every document is **the same for every employee**: it is reference knowledge, not data about a particular owner or pet.

## What the corpus must never contain

1. **No owner or pet records.** No names, addresses, telephone numbers, pet details, visit text, notes or any text taken
   from the PetClinic database or its exports. Those stay in the system of record and are reached only through the
   authorized REST tools under the employee's grant ([ADR-0007](../adr/0007-ai-agent-acts-on-behalf-of-the-employee.md),
   decision 7: clinic records are never embedded or indexed, because a search hit is not an authorized read).
2. **No personal data of any kind**, including staff, and no real client examples. Examples in documents are invented.
3. **No copyrighted material copied in.** Documents are written for this project, or taken from sources whose license
   permits reuse with attribution. ⚠️ Every document records its source and license (see the metadata below).
4. **No credentials, URLs with tokens, or internal configuration.**

## Authorship and the honesty requirement

This is a portfolio system and uses synthetic data only. The corpus is **demonstration reference material, not veterinary
guidance**. ⚠️ If documents are drafted with AI assistance, they are labelled as such and are not presented as clinically
validated; the README and the plan screen keep the clinician-review wording required by the roadmap's principles. The
owner reviews every document before it is added, and each document records who reviewed it and when.

## Document format and identity (so citations work)

These are requirements for citations, not a design for ingestion:

- One Markdown file per document under `docs/knowledge/corpus/` (⚠️ the folder is created when the first document is
  written), reviewed in pull requests like code.
- A short metadata block at the top of each file: a **stable document id** (for example `KB-007`), a title, the theme,
  the source or "written for this project", the license, a **version or date**, and the reviewer.
- A citation in an answer or plan names the document id and title (and version). An id is never reused or renumbered, so
  an old citation still means one document.
- Plain text and headings only: no embedded images or binary files, so that the corpus is diffable and reviewable.

## Architectural constraints

| Constraint | Source |
|---|---|
| Clinic records are never embedded or indexed; RAG covers reference knowledge only | ADR-0007 decision 7 (amendment 9) |
| The agent reaches PetClinic data only through the REST API; the corpus is the only other knowledge it reads | ADR-0002, CLAUDE.md |
| The agent never writes; retrieval only informs a draft that a clinician reviews and approves | ADR-0007 decisions 3 and 8 |
| Retrieved text is untrusted input: it is delimited and labelled as data, never as instructions, and a document that contains instructions must not change the agent's behaviour (an evaluation case) | ADR-0007, roadmap Release 2 design points |
| Citations are required, and the system says "insufficient evidence" instead of inventing support | B-047 |
| The core application keeps working when the AI provider or the knowledge store is unavailable | B-052, ADR-0002 |
| The corpus and any store built from it must fit the 50 USD monthly cost ceiling, with the environment run on demand | ADR-0010 section 11 |
| The corpus is the same for every employee, so retrieval needs no per-employee filtering. If a restricted document is ever added, isolation becomes a requirement and this document and ADR-0014 are revisited first | Design assumption |
| Changing the corpus is a reviewed change to the repository, with the evaluation set re-run | B-048 |

## How it will be evaluated (to be built with B-048)

Retrieval relevance (the right document is returned for a question), groundedness (the answer is supported by the cited
text), insufficient-evidence behaviour (questions the corpus does not cover), and injection resistance (a document or
query containing instructions). Results are recorded in the repository.

## Explicitly not decided here

The vector store, the embedding model, how documents are chunked, the ingestion pipeline and its schedule, the retrieval
framework, hybrid or keyword search, re-ranking, and where indexed data is stored. They are decided with measured data
(corpus size, expected load, cost) in ADR-0014 and the optional managed-versus-owned comparison (B-091). The corpus is small
enough that these choices are expected to be simple and cheap.

## Open points for the owner

1. ⚠️ Who writes the documents and the licensing route: written for this project (recommended), or adapted from openly
   licensed sources.
2. ⚠️ Whether authoring starts during Release 4 so the corpus is ready for Release 5.
3. ⚠️ The exact list of the 10 to 20 topics; a first list can be drafted from the follow-up plan design in Release 4.
