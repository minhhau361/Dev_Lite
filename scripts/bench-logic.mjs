import fs from 'node:fs';

const ITERATIONS = 20000;
const SEQ_LEN = 500;
const history = Array.from({ length: SEQ_LEN }, (_, i) => ((i * 7 + (i >> 2)) % 3 === 0 ? 'H' : 'L'));

function runPass(tokens) {
  const total = tokens.length;
  let low = 0;
  let high = 0;
  let maxLow = 0;
  let maxHigh = 0;
  let dragonRuns = 0;
  let runToken = null;
  let runLen = 0;

  for (let i = 0; i < total; i++) {
    const t = tokens[i];
    if (t === 'L') low++;
    else high++;
    if (t === runToken) {
      runLen++;
    } else {
      if (runLen >= 4) dragonRuns++;
      runToken = t;
      runLen = 1;
    }
    if (t === 'L' && runLen > maxLow) maxLow = runLen;
    if (t === 'H' && runLen > maxHigh) maxHigh = runLen;
  }
  if (runLen >= 4) dragonRuns++;

  let pct = Math.floor((low * 100) / total);
  if (pct === 50) pct = 53;
  return pct + maxLow + maxHigh + dragonRuns + high;
}

// Warmup
let sink = 0;
for (let i = 0; i < 1500; i++) sink += runPass(history);

const start = process.hrtime.bigint();
for (let i = 0; i < ITERATIONS; i++) sink += runPass(history);
const elapsedMs = Number(process.hrtime.bigint() - start) / 1e6;

const result = {
  engine: 'js-v8',
  iterations: ITERATIONS,
  sequence_length: SEQ_LEN,
  elapsed_ms: Number(elapsedMs.toFixed(2)),
  us_per_op: Number(((elapsedMs * 1000) / ITERATIONS).toFixed(3)),
  ops_per_sec: Math.round((ITERATIONS / elapsedMs) * 1000),
  checksum: sink,
};

const outPath = process.argv[2] || 'bench-logic-js.json';
fs.writeFileSync(outPath, JSON.stringify(result, null, 2));
console.log(JSON.stringify(result));
