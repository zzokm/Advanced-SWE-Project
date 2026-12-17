# ElectroCo timeout TDD evidence

This records a new, verifiable test-first sequence for **Y-TDD-01**. It does not claim that the implementation was historically developed test-first before this sequence.

## Red

Added `gatewayTimeoutResponseMapsToBillerTimeoutException` to `ElectroCoGatewayTest`. The test makes the mock ElectroCo inquiry endpoint return HTTP 504 and expects `BillerTimeoutException`.

- Commit: `6017056` (`test: cover ElectroCo gateway timeout responses`)
- Command: `mvn -o -Dtest=ElectroCoGatewayTest#gatewayTimeoutResponseMapsToBillerTimeoutException test`
- Result: failed as expected. The gateway returned `BillerGatewayException` with `BILLER_ERROR`, so an upstream gateway timeout was exposed as a generic provider error.

## Green

Updated `ElectroCoGateway` to classify HTTP 408 and 504 as `BillerTimeoutException`, preserving the existing mapping for other error responses.

- Commit: `0165ef2` (`fix: classify ElectroCo gateway timeout responses`)
- Command: `mvn -o -Dtest=ElectroCoGatewayTest#gatewayTimeoutResponseMapsToBillerTimeoutException test`
- Result: passed, one test with no failures or errors.

## Cleanup

Extracted the timeout status predicate and adjusted the focused test setup to cover both HTTP 408 and 504 while avoiding duplicated setup.

- Commit: `2160a52` (`refactor: consolidate ElectroCo timeout handling`)
- Command: `mvn -o -Dtest=ElectroCoGatewayTest test`
- Result: passed, all seven tests in `ElectroCoGatewayTest`.

The complete local Maven suite and Spotless check were also run after the resilience and deployment changes in the same PR. Their current results are recorded in the PR and CI status. These commits are unmerged until the PR lands, and the TDD evidence counts as pending review until then.

## Review notes

The test addresses provider responses 408 and 504. A socket-level client timeout is a separate failure mode and remains covered by the existing timeout handling tests. The behavior is limited to ElectroCo's HTTP gateway and does not change other biller adapters.
