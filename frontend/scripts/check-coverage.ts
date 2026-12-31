const THRESHOLDS = { lines: 0.9, functions: 0.8 } as const;

const lcov = await Bun.file('coverage/lcov.info').text();

let linesFound = 0;
let linesHit = 0;
let functionsFound = 0;
let functionsHit = 0;

for (const rawLine of lcov.split(/\r?\n/)) {
  const line = rawLine.trim();
  if (line.startsWith('LF:')) linesFound += Number(line.slice(3));
  else if (line.startsWith('LH:')) linesHit += Number(line.slice(3));
  else if (line.startsWith('FNF:')) functionsFound += Number(line.slice(4));
  else if (line.startsWith('FNH:')) functionsHit += Number(line.slice(4));
}

function ratio(hit: number, found: number): number {
  return found === 0 ? 1 : hit / found;
}

const lines = ratio(linesHit, linesFound);
const functions = ratio(functionsHit, functionsFound);
const percent = (value: number) => `${(value * 100).toFixed(2)}%`;

console.log(
  `Coverage: lines ${percent(lines)} (min ${percent(THRESHOLDS.lines)}), functions ${percent(functions)} (min ${percent(THRESHOLDS.functions)})`
);

if (lines < THRESHOLDS.lines || functions < THRESHOLDS.functions) {
  console.error('Coverage thresholds not met');
  process.exit(1);
}
