// @vitest-environment node
import { readFileSync } from 'node:fs'
import { createRequire } from 'node:module'
import { describe, expect, it } from 'vitest'

// S15P21A308-424 / NFR-026: exercise the checked-in YAML, including its anchors.
// This deliberately models only our equality/changes/when rules. It is NOT
// GitLab CI Lint or a Runner simulation; new rule syntax requires server validation.
const { load } = createRequire(import.meta.url)('js-yaml') as {
  load: (source: string) => unknown
}
type Rule = { if?: string; changes?: string[]; when?: string }
type Job = {
  rules?: Rule[]
  script?: string[]
  needs?: { job: string; artifacts?: boolean; optional?: boolean }[]
  interruptible?: boolean
  allow_failure?: boolean
}
type Context = { source: string; branch?: string; files: string[] }
const config = load(readFileSync(new URL('../../.gitlab-ci.yml', import.meta.url), 'utf8')) as
  Record<string, Job> & { workflow: { rules: Rule[] } }
const jobs = Object.entries(config as Record<string, Job>)
  .filter(([name, job]) => !name.startsWith('.') && job.script)

function included(rules: Rule[], context: Context): boolean {
  const variables: Record<string, string> = {
    CI_PIPELINE_SOURCE: context.source,
    CI_COMMIT_BRANCH: context.branch ?? '',
    CI_DEFAULT_BRANCH: 'master',
  }
  for (const rule of rules) {
    if (Object.keys(rule).some((key) => !['if', 'changes', 'when'].includes(key))
        || (rule.when && !['never', 'on_success', 'always'].includes(rule.when))) {
      throw new Error('Unsupported CI rule: validate new syntax with GitLab CI Lint')
    }
    if (rule.if) {
      const match = /^\$(\w+) == (?:"([^"]*)"|\$(\w+))$/.exec(rule.if)
      if (!match) throw new Error(`Unsupported CI expression: ${rule.if}`)
      if (variables[match[1]!] !== (match[2] ?? variables[match[3]!])) continue
    }
    // GitLab changes compares MR vs target, push vs previous commit. Without a
    // push/MR diff (web/schedule), changes is true. Callers supply changed paths.
    if (rule.changes && ['push', 'merge_request_event'].includes(context.source)) {
      const matches = rule.changes.some((pattern) => {
        if (pattern.endsWith('/**/*')) {
          return context.files.some((file) => file.startsWith(pattern.slice(0, -4)))
        }
        if (/[?*[{]/.test(pattern)) throw new Error(`Unsupported CI glob: ${pattern}`)
        return context.files.includes(pattern)
      })
      if (!matches) continue
    }
    return rule.when !== 'never'
  }
  return false
}

function selected(context: Context): string[] {
  if (!included(config.workflow.rules, context)) return []
  return jobs.filter(([, job]) => job.rules
    ? included(job.rules, context)
    : context.source !== 'merge_request_event').map(([name]) => name).sort()
}

const allJobs = ['ai', 'backend', 'compose', 'contract', 'frontend', 'parity', 'seed-fixture']

describe('S15P21A308-424 / NFR-026 CI selection policy', () => {
  it.each([
    ['backend', ['backend/gateway-api/src/main/Example.java'], ['backend', 'contract', 'parity']],
    ['frontend', ['frontend/src/app/App.tsx'], ['frontend', 'parity']],
    ['API types', ['frontend/src/shared/api/schema.d.ts'], ['backend', 'contract', 'frontend', 'parity']],
    ['AI', ['ai/ai-service/app/main.py'], ['ai', 'parity']],
    ['Compose', ['docker-compose.prod.yml'], ['compose', 'parity']],
    ['environment', ['.env.example'], ['compose', 'parity']],
    ['seed', ['infra/seed/fixtures/example.json'], ['backend', 'compose', 'contract', 'parity', 'seed-fixture']],
    ['Gradle', ['build.gradle'], ['backend', 'contract', 'parity']],
    ['docs only', ['docs/CURRENT_STATE.md'], ['parity']],
    ['parity tool', ['docs/reviews/tools/validate-ai-contract-parity.cjs'], ['parity']],
    ['CI definition', ['.gitlab-ci.yml'], allJobs],
    ['mixed changes', ['docs/CURRENT_STATE.md', 'backend/example.java', 'frontend/src/app/App.tsx'],
      ['backend', 'contract', 'frontend', 'parity']],
  ])('MR: %s runs the required checks without unrelated heavy jobs', (_, files, expected) => {
    const selectedJobs = selected({ source: 'merge_request_event', files })
    expect(selectedJobs).toEqual(expected)
    for (const name of selectedJobs) {
      for (const need of config[name]?.needs ?? []) {
        if (!need.optional) expect(selectedJobs).toContain(need.job)
      }
    }
  })

  it('does not create a feature push pipeline alongside its MR pipeline', () => {
    expect(selected({ source: 'push', branch: 'feature/example', files: ['.gitlab-ci.yml'] })).toEqual([])
  })

  it.each(['Develop', 'master'])('keeps %s branch verification after merge', (branch) => {
    expect(selected({ source: 'push', branch, files: ['backend/example.java'] }))
      .toEqual(['backend', 'contract', 'parity'])
    expect(selected({ source: 'push', branch, files: ['README.md'] })).toEqual(['parity'])
  })

  it('does not enable tag pipelines', () => {
    expect(selected({ source: 'push', files: ['.gitlab-ci.yml'] })).toEqual([])
  })

  it.each(['web', 'schedule'])('preserves existing Develop %s runs without a push diff', (source) => {
    expect(selected({ source, branch: 'Develop', files: [] })).toEqual(allJobs)
  })

  it('requires fresh Gradle test execution and the backend artifact for contract checks', () => {
    const command = config.backend!.script!.find((line) => line.startsWith('./gradlew '))!.split(/\s+/)
    expect(command).toEqual(expect.arrayContaining(['test', '--rerun-tasks', '--no-build-cache']))
    expect(config.contract!.needs).toContainEqual({ job: 'backend', artifacts: true })
  })

  it('keeps selected checks cancellable and their failures visible', () => {
    for (const [, job] of jobs) {
      expect(job.interruptible).toBe(true)
      expect(job.allow_failure ?? false).toBe(false)
    }
  })
})
