// Reuse font assets from the user-provided offline design. Never evaluate its scripts.
// Run once: node scripts/import-prototype-fonts.mjs <absolute-prototype-html>
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import { gunzipSync } from 'node:zlib'

const source = process.argv[2]
if (!source || !path.isAbsolute(source)) throw new Error('Expected an absolute prototype path')
const html = fs.readFileSync(source, 'utf8')
const read = (type) =>
  JSON.parse(
    html.match(new RegExp('<script type="__bundler/' + type + '">([\\s\\S]*?)</script>'))?.[1] ??
      'null',
  )
const template = read('template')
const manifest = read('manifest')
if (typeof template !== 'string' || !manifest) throw new Error('Unsupported prototype bundle')
const root = fileURLToPath(new URL('../', import.meta.url))
const output = path.join(root, 'public/fonts/prototype')
fs.mkdirSync(output, { recursive: true })
const contains = (ranges, point) =>
  ranges.split(',').some((range) => {
    const [low, high = low] = range.trim().replace(/^U\+/i, '').split('-')
    return point >= parseInt(low, 16) && point <= parseInt(high, 16)
  })
const rules = []
let bytes = 0
for (const match of template.matchAll(/@font-face\s*\{([^}]+)\}/g)) {
  const body = match[1]
  const pretendard = /font-family:\s*'Pretendard Variable'/.test(body)
  const wordmark = /font-family:\s*'Gowun Batang'/.test(body) && /font-weight:\s*700/.test(body)
  const range = body.match(/unicode-range:\s*([^;]+)/)?.[1]
  if (
    !pretendard &&
    !(wordmark && range && [...'앞서가게'].some((char) => contains(range, char.codePointAt(0))))
  )
    continue
  const id = body.match(/url\("([a-f0-9-]+)"\)/)?.[1]
  const entry = manifest[id]
  if (!entry || !/font|woff/.test(entry.mime)) throw new Error('Missing font ' + id)
  const raw = Buffer.from(entry.data, 'base64')
  const font = entry.compressed ? gunzipSync(raw) : raw
  if (font.subarray(0, 4).toString() !== 'wOF2') throw new Error('Not a WOFF2 font')
  const file = path.join(output, id + '.woff2')
  if (fs.existsSync(file) && !fs.readFileSync(file).equals(font))
    throw new Error('Existing font differs: ' + file)
  fs.writeFileSync(file, font)
  bytes += font.length
  rules.push(
    '@font-face {' +
      body.replace('url("' + id + '")', 'url("/fonts/prototype/' + id + '.woff2")') +
      '}',
  )
}
// Generated CSS and unchanged binary font subsets only; no prototype runtime/code is copied.
fs.writeFileSync(
  path.join(root, 'src/features/dashboard/prototype-fonts.css'),
  '/* Generated from the user-provided prototype. See public/fonts/prototype/OFL.txt. */\n' +
    rules.join('\n'),
)
console.log(JSON.stringify({ fontFaces: rules.length, bytes, output }))
