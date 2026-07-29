# Enrola backend Spec proof

This directory is the smallest real Spring Boot slice needed for the backend
Spec decision. It is a proof of the intended package boundaries, not an approved
backend Build.

The proof contains only:

- a pure Java conversation aggregate with legal state transitions;
- an application service that owns automatic-send eligibility;
- explicit model, evaluator, sender, clock, and repository ports;
- deterministic in-process fixture adapters;
- a Spring MVC HTTP adapter and full-context HTTP tests.

It contains no database, model call, OAuth token handling, SMS/CRM provider,
authentication, deployment, or production policy implementation.

Run it with the exact container command recorded in
`../backend-spec/evidence/proof-run.md`.
