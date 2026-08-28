## Overview

> What was implemented or changed in this Merge Request?

## Jira Issue

- Jira Key:
- Jira Link:

## Requirements

> Which FR / NFR / BR does this implement?

-

## Changes

### Change Type

- [ ] New feature
- [ ] Bug fix
- [ ] Refactoring
- [ ] Test addition or update
- [ ] Documentation update
- [ ] Environment or build configuration
- [ ] Breaking change
- [ ] Other

## Implementation Details

-
-
-

## DB Change

> Write `None` when this section is not applicable.

- Service:
- Migration file:
- Schema:
- Requires `down -v`: No

## Event / API Change

> Write `None` when this section is not applicable.

- Topic or Endpoint:
- schemaVersion changed:
- ENGINE_VERSION changed:
- Consumer deployed first:

## Test Results

- [ ] `./gradlew test` passes (including ArchUnit rules).
- [ ] Verified that the feature works correctly in the local environment.
- [ ] Verified the primary success scenarios.
- [ ] Verified failure and exception scenarios.
- [ ] Verified that existing features have no regression issues.

### Test Steps

1.
2.
3.

## Related Merge Requests

- EDGE:
- FINANCIAL:
- SCENARIO:
- NOTIFICATION:
- AI:
- FE:
- INFRA:

## Checklist

- [ ] Is the target branch `Develop`?
- [ ] Does the branch name include the Jira key at the end?
- [ ] Does each commit message include the same Jira key at the beginning?
- [ ] Does the MR title include the same Jira key and part at the beginning?
- [ ] Are the branch name, commit messages, and MR title written in English?
- [ ] Does `./gradlew test` pass?
- [ ] Are unnecessary files excluded?
- [ ] Are API keys, passwords, and account numbers excluded from the source code?
- [ ] Does the code stay within its own service and schema?
- [ ] Are all monetary values integer won (BIGINT / long)?
- [ ] Was the API specification updated when the API changed?
- [ ] Was `docs/event-contract.md` updated when the event changed?
- [ ] Was `ENGINE_VERSION` bumped when the calculation changed?
- [ ] Is the impact of the breaking change documented?
- [ ] Are related MRs from other services ready?
- [ ] Are the Jira acceptance criteria satisfied?

## Breaking Change

> Write `None` when this section is not applicable.

- Change:
- Impact:
- Migration or application steps:

## Screenshots

> Attach screenshots when the UI has changed.

## Notes

> Add any information reviewers should know.
