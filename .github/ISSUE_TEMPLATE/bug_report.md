---
name: "🐛 Bug Report"
about: Report a reproducible bug, logic defect, or failed test case
title: "[BUG]: <short description>"
labels: ["bug"]
assignees: ""
---

### Bug Description
<!-- A clear and concise description of what the bug is. -->

### Affected Module
<!-- Select the affected module(s): Accounts & Wallet, Biller Catalog, Payment Processing, Biller Integration, Fees & Commissions, Notifications, Fraud Checks, Reconciliation, DevOps/CI -->
- **Module:** 

### Steps to Reproduce
1. Go to '...'
2. Execute '...'
3. See error

### Expected Behavior
<!-- What you expected to happen per the project brief and specifications. -->

### Actual Behavior / Logs
<!-- What actually happened, including stack traces, HTTP status codes, or error logs. -->

### Invariant / Financial Risk
- [ ] Involves balance discrepancy / negative balance
- [ ] Involves duplicate charges / idempotency failure
- [ ] Involves illegal payment state transition (violates Section 2.5)
- [ ] None of the above
