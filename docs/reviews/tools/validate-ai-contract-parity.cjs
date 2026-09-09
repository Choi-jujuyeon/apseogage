#!/usr/bin/env node
/**
 * Tool Gateway 복제 정합 검사 (OQ-015).
 *
 * simulation-service 와 financial-service 는 Tool Gateway 기계를 **복제**해서 갖는다.
 * ArchUnit 이 크로스 서비스 import 를 막고 공유 라이브러리 모듈이 없어 그렇게 했다
 * (PublicId·ErrorCode·BusinessException 도 같은 관례를 따른다).
 *
 * 복제의 유일한 위험은 **한쪽만 고치는 것**이다. 이 스크립트는 두 디렉터리의 파일을
 * 텍스트로 읽어, package 선언만 다르고 나머지는 같은지 확인한다.
 *
 * Gradle 모듈이 분리돼 있어 테스트 코드에서는 이 비교를 할 수 없다 — 그래서 스크립트다.
 * 각 서비스 안의 계약값 자체는 ToolGatewayContractTest 가 리터럴로 잠근다.
 *
 *   node docs/reviews/tools/validate-ai-contract-parity.cjs
 *
 * exit 0 = 일치 / exit 1 = 어긋남
 */
'use strict';

const fs = require('fs');
const path = require('path');

const ROOT = path.resolve(__dirname, '..', '..', '..');

const LEFT = {
  service: 'simulation-service',
  pkg: 'com.ssafy.apseogage.simulation',
  dir: path.join(ROOT, 'backend/simulation-service/src/main/java/com/ssafy/apseogage/simulation/ai/toolgateway'),
};
const RIGHT = {
  service: 'financial-service',
  pkg: 'com.ssafy.apseogage.financial',
  dir: path.join(ROOT, 'backend/financial-service/src/main/java/com/ssafy/apseogage/financial/ai/toolgateway'),
};

/**
 * 서비스마다 다른 것이 정상인 파일.
 *
 * ToolCode 는 그 서비스가 허용하는 Tool 목록 = Allowlist 자체다. 같을 수가 없다.
 * infrastructure/** 는 각자의 스키마를 읽는 구현이다.
 */
const DIVERGENT = [
  'domain/ToolCode.java',
  /^infrastructure\//,
];

function isDivergent(rel) {
  return DIVERGENT.some((d) => (typeof d === 'string' ? d === rel : d.test(rel)));
}

function listJava(dir) {
  const out = [];
  (function walk(cur) {
    for (const entry of fs.readdirSync(cur, { withFileTypes: true })) {
      const full = path.join(cur, entry.name);
      if (entry.isDirectory()) walk(full);
      else if (entry.name.endsWith('.java')) out.push(path.relative(dir, full).split(path.sep).join('/'));
    }
  })(dir);
  return out.sort();
}

/** package 만 상대 서비스 것으로 바꿔서 비교한다. 줄바꿈 차이는 무시한다. */
function normalize(source, fromPkg, toPkg) {
  return source
    .split(fromPkg).join(toPkg)
    .replace(/\r\n/g, '\n')
    .replace(/\s+$/, '');
}

const problems = [];

for (const side of [LEFT, RIGHT]) {
  if (!fs.existsSync(side.dir)) {
    console.error(`FAIL  ${side.service} 의 toolgateway 디렉터리가 없다: ${side.dir}`);
    process.exit(1);
  }
}

const leftFiles = listJava(LEFT.dir);
const rightFiles = listJava(RIGHT.dir);

const shared = leftFiles.filter((f) => !isDivergent(f));
const sharedRight = rightFiles.filter((f) => !isDivergent(f));

// 1) 한쪽에만 있는 기계 파일 — 복제가 빠졌거나 한쪽에만 추가됐다.
for (const f of shared) {
  if (!sharedRight.includes(f)) {
    problems.push(`${f} — ${LEFT.service} 에만 있다. ${RIGHT.service} 에 복제되지 않았다`);
  }
}
for (const f of sharedRight) {
  if (!shared.includes(f)) {
    problems.push(`${f} — ${RIGHT.service} 에만 있다. ${LEFT.service} 에 반영되지 않았다`);
  }
}

// 2) 양쪽에 있는 기계 파일의 내용 — package 를 맞춘 뒤 같아야 한다.
let compared = 0;
for (const f of shared) {
  if (!sharedRight.includes(f)) continue;
  compared += 1;

  const l = normalize(fs.readFileSync(path.join(LEFT.dir, f), 'utf8'), LEFT.pkg, RIGHT.pkg);
  const r = normalize(fs.readFileSync(path.join(RIGHT.dir, f), 'utf8'), LEFT.pkg, RIGHT.pkg);

  if (l !== r) {
    const ll = l.split('\n');
    const rl = r.split('\n');
    const at = ll.findIndex((line, i) => line !== rl[i]);
    problems.push(
      `${f} — 내용이 다르다 (${at + 1}번째 줄)\n` +
      `      ${LEFT.service}: ${JSON.stringify((ll[at] || '(줄 없음)').trim())}\n` +
      `      ${RIGHT.service}: ${JSON.stringify((rl[at] || '(줄 없음)').trim())}`
    );
  }
}

// 3) 서비스별로 달라야 하는 파일이 실제로 있는지 — 없으면 복제가 미완이다.
for (const side of [LEFT, RIGHT]) {
  const files = listJava(side.dir);
  if (!files.includes('domain/ToolCode.java')) {
    problems.push(`${side.service} 에 domain/ToolCode.java 가 없다 — Allowlist 가 비어 있다`);
  }
  if (!files.some((f) => f.startsWith('infrastructure/'))) {
    problems.push(`${side.service} 에 infrastructure Tool 구현이 없다`);
  }
}

const result = {
  checkedAt: new Date().toISOString(),
  left: LEFT.service,
  right: RIGHT.service,
  sharedFilesCompared: compared,
  divergentByDesign: leftFiles.filter(isDivergent).concat(rightFiles.filter(isDivergent)),
  problems,
};

if (problems.length > 0) {
  console.error(`FAIL  Tool Gateway 복제가 어긋났다 (${problems.length}건)\n`);
  for (const p of problems) console.error(`  - ${p}`);
  console.error('\n한쪽만 고쳤다. 양쪽을 같게 맞추거나, 의도한 분기라면 이 스크립트의 DIVERGENT 에 추가한다.');
  process.exit(1);
}

console.log(`PASS  기계 파일 ${compared}개가 일치한다 (package 선언만 다르다).`);
console.log(`      서비스별로 다른 것이 정상인 파일: ${result.divergentByDesign.join(', ')}`);
