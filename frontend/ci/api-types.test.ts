// @vitest-environment node
import { execFileSync } from 'node:child_process'
import { mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { describe, expect, it } from 'vitest'

const frontend = process.cwd()
const { scripts } = JSON.parse(readFileSync(join(frontend, 'package.json'), 'utf8'))

describe('S15P21A308-424 / NFR-026 generated API contract', () => {
  it.each(['api:types', 'api:types:file'])('%s ignores property order but detects type changes', (script) => {
    const directory = mkdtempSync(join(tmpdir(), 'api-types-'))
    const input = join(directory, 'openapi.json')
    const output = join(directory, 'schema.d.ts')
    // Exercise the actual package command with only its I/O redirected to a fixture.
    const args = scripts[script].split(/\s+/).slice(1)
    args[0] = input
    args[args.indexOf('-o') + 1] = output
    const generate = (properties: Record<string, { type: string }>) => {
      writeFileSync(input, JSON.stringify({
        openapi: '3.1.0',
        info: { title: 'Contract ordering regression', version: '1' },
        paths: {},
        components: { schemas: { JsonNode: { type: 'object', properties } } },
      }))
      execFileSync(process.execPath, [join(frontend, 'node_modules/openapi-typescript/bin/cli.js'), ...args], {
        cwd: frontend,
        stdio: 'pipe',
        timeout: 30_000,
      })
      return readFileSync(output, 'utf8')
    }
    try {
      const original = generate({ string: { type: 'boolean' }, missingNode: { type: 'boolean' } })
      const reordered = generate({ missingNode: { type: 'boolean' }, string: { type: 'boolean' } })
      expect(reordered).toBe(original)
      const changed = generate({ missingNode: { type: 'boolean' }, string: { type: 'string' } })
      expect(changed).not.toBe(original)
      expect(changed).toContain('string?: string;')
    } finally {
      rmSync(directory, { recursive: true, force: true })
    }
  }, 60_000)
})
