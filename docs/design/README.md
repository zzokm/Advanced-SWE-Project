# PayLink Phase 1 - Design Pack (Draft)

**Status**: Draft created by Member B (Joy) for team review.  
**Owner note**: User chose option (b) - full design pack drafted; assigned owners should review/modify their artifacts before submission.

## Scope

This folder contains Phase 1 design-pack source files required by the brief:
- Use-case diagram
- Domain class diagram
- Sequence diagram: "pay a bill"
- Sequence diagram: "refund a failed payment"
- Payment state diagram (section 2.5)
- ER diagram

All diagrams are **PlantUML source files** (`.puml`), not screenshots. No rendered images are included unless requested.

## Ownership (from Phase 1 Task Distribution)

| Artifact | File | Assigned owner | Drafted by | Review status |
|----------|------|----------------|------------|---------------|
| Architecture design (B1) | `architecture/B1-architecture.md` | Member B (Joy) | Joy/AI | Draft |
| Use-case diagram (A4) | `plantuml/A4-use-case.puml` | Member A | Joy/AI | Draft - needs Member A review |
| Domain class diagram (B2) | `plantuml/B2-domain-class.puml` | Member B (Joy) | Joy/AI | Draft |
| Payment state diagram (B3) | `plantuml/B3-payment-state.puml` | Member B (Joy) | Joy/AI | Draft |
| Sequence: pay a bill (D1) | `plantuml/D1-sequence-pay-bill.puml` | Member D | Joy/AI | Draft - needs Member D review |
| Sequence: refund failed payment (D2) | `plantuml/D2-sequence-refund-failed.puml` | Member D | Joy/AI | Draft - needs Member D review |
| ER diagram (D3) | `plantuml/D3-er-diagram.puml` | Member D | Joy/AI | Draft - needs Member D review |

## Conventions

- **Format**: PlantUML (`.puml`) source.
- **Consistency**: Class/state/table names should stay aligned across B2, B3, D1, D2, D3.
- **Payment states**: Must match brief section 2.5 exactly.
- **Money**: Exact decimal types, never floating point. Balances computed from ledger entries.
- **Unknown payments**: Never refunded automatically; only after system is sure biller did not receive payment (`Unknown -> Failed -> Refunded`).
- **Tech stack**: Not decided by team yet; architecture is stack-agnostic.

## Rendering (optional, local)

If you need images later, render with PlantUML locally, for example:

```bash
plantuml docs/design/plantuml/*.puml
```

Do not commit screenshots as design-pack substitutes; the brief requires source files.
