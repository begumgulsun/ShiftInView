# Technical Decisions

## 1. Popularity does not define evidence quality

Reader engagement and credibility-related intelligence are modeled separately. A highly rated or widely followed reader can be socially influential without changing the evidence quality of the underlying development.

**Why:** popularity is useful context, but treating popularity as proof creates a feedback loop in which attention can be mistaken for reliability.

## 2. Developments are more important than duplicate headlines

The product model groups coverage around underlying developments rather than treating every article as a unique event.

**Why:** technology news often contains repeated coverage with very little new information. A development-first model makes it easier to show material changes and independent reporting.

## 3. Personalization should not rewrite shared facts

Interests, follows and reader behavior can influence ranking and discovery. They do not modify the shared evidence state of a development.

**Why:** personalization should determine *what a user sees first*, not *what the system claims is true*.

## 4. Source content and interface language are separate

Changing the application language changes product UI and explanations. Source-originated text remains distinguishable and can be translated explicitly.

**Why:** silent translation can hide provenance and can introduce meaning changes without the reader noticing.

## 5. Public portfolio mode should not require private infrastructure

A fictional preview path is available when production Firebase configuration is absent.

**Why:** academic reviewers should be able to inspect product behavior without receiving private credentials or privileged backend access.

## 6. Security-sensitive state is server-owned where appropriate

Firestore/Storage rules and backend policy boundaries are used for state that should not be trusted to arbitrary client writes.

**Why:** a mobile client is not a trusted authority for moderation, privileged account state or server-owned intelligence calculations.
