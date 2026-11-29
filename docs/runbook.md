# Runbook

## A canary is paused with "Inconclusive"
1. In the RCC gate table, check the sample count. The thresholds are 30 requests and 10 orders per 2 minutes.
2. Run `kubectl get pods -l app=load-generator` and check that the traffic generator is running.
3. Check that Prometheus is scraping the canary: `up{role="canary"}` should be 1.
4. Once there is enough data, analysis resumes on its own. You can also **Resume** in the RCC after checking the readings.

## A canary was aborted
1. This is the system working as intended. Stable is already serving 100%.
2. In the RCC *Progressive delivery* page, see which gate failed and its value.
3. Fix the change, or revert the commit. A new commit produces a new candidate.
4. **Retry** re-runs the same candidate. Use it only when the failure was environmental, for example a Prometheus blip.

## Roll back a release that already reached 100%
`git revert <release commit>` and push. Argo CD syncs the previous digest, and it goes through the canary like any other change.

## Emergency stop
In the RCC, **Abort** (operator role), or `kubectl argo rollouts abort cloudcart-backend -n default`. Both are audited by the RCC, the first directly and the second through the Rollout status.

## Fault Lab is stuck in a mode
Faults expire after `maxDuration` (15 min) by design. To reset at once: `POST /api/v1/faults/reset` with `X-Operator-Token`, or use **Reset** in the CloudCart Fault Lab.

## Rotate credentials
Delete the line from `.lab-credentials`, re-run `scripts/create-secrets.sh`, then `kubectl rollout restart deploy/release-control-center`. CloudCart picks up its new token on the next rollout.
