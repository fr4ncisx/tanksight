import { spawnSync } from 'node:child_process';
import { copyFileSync, existsSync } from 'node:fs';
import { request as httpsRequest } from 'node:https';
import { createConnection } from 'node:net';
import { dirname, isAbsolute, resolve } from 'node:path';
import { createInterface } from 'node:readline/promises';
import { stdin, stdout } from 'node:process';
import { fileURLToPath } from 'node:url';

const ROOT = dirname(fileURLToPath(import.meta.url));
const COMPOSE_FILE = resolve(ROOT, 'compose.yaml');
const ENV_FILE = resolve(ROOT, '.env');
const ENV_EXAMPLE_FILE = resolve(ROOT, '.env.example');
const PUBLIC_HOST = 'tanksight.localhost';
const PUBLIC_URL = `https://${PUBLIC_HOST}`;
const FORBIDDEN_PUBLIC_KEYS = ['etaMinutes', 'levelPct', 'levelMeters', 'volumeM3'] as const;
const CERT_FILES = [
  'infra/certs/tanksight.crt',
  'infra/certs/tanksight.key',
  'infra/certs/jwt-private.pem',
  'infra/certs/jwt-public.pem'
] as const;

interface ComposeServiceRow {
  Service: string;
  State: string;
  Health?: string;
}

interface HealthCheckResult {
  path: string;
  ok: boolean;
  detail: string;
}

function fail(message: string): never {
  console.error(`Error: ${message}`);
  process.exit(1);
}

function runCmd(command: string, args: string[], capture = false): { status: number; stdout: string; stderr: string } {
  const result = spawnSync(command, args, {
    cwd: ROOT,
    encoding: 'utf8',
    stdio: capture ? ['ignore', 'pipe', 'pipe'] : 'inherit'
  });
  return {
    status: result.status ?? 1,
    stdout: typeof result.stdout === 'string' ? result.stdout : '',
    stderr: typeof result.stderr === 'string' ? result.stderr : ''
  };
}

function composeArgs(envFile: string, extra: string[]): string[] {
  return ['compose', '-f', COMPOSE_FILE, '--env-file', envFile, ...extra];
}

function ensureDocker(): void {
  const checkCli = runCmd('docker', ['--version'], true);
  if (checkCli.status !== 0) {
    fail('Docker CLI no está instalado o no está en PATH.');
  }
  const checkDaemon = runCmd('docker', ['info'], true);
  if (checkDaemon.status !== 0) {
    fail('Docker Engine / Docker Desktop no está corriendo.');
  }
}

function composeConfigValid(envFile: string): { ok: boolean; stderr: string } {
  const res = runCmd('docker', composeArgs(envFile, ['config', '--quiet']), true);
  return { ok: res.status === 0, stderr: res.stderr.trim() };
}

function ensureEnvFile(customEnv: string | null): string {
  if (customEnv) {
    const target = isAbsolute(customEnv) ? customEnv : resolve(ROOT, customEnv);
    if (!existsSync(target)) {
      fail(`No se encontró el archivo de entorno: ${target}`);
    }
    return target;
  }
  if (!existsSync(ENV_FILE)) {
    if (!existsSync(ENV_EXAMPLE_FILE)) {
      fail('Falta .env.example en la raíz del proyecto.');
    }
    copyFileSync(ENV_EXAMPLE_FILE, ENV_FILE);
    console.log('Creado .env a partir de .env.example (solo placeholders locales).');
    return ENV_FILE;
  }
  const checkLocal = composeConfigValid(ENV_FILE);
  if (!checkLocal.ok && existsSync(ENV_EXAMPLE_FILE)) {
    const checkExample = composeConfigValid(ENV_EXAMPLE_FILE);
    if (checkExample.ok) {
      console.log('Aviso: tu .env local está incompleto frente a .env.example; usando .env.example para esta ejecución.');
      return ENV_EXAMPLE_FILE;
    }
  }
  return ENV_FILE;
}

function ensureCerts(): void {
  const missing = CERT_FILES.filter((rel) => !existsSync(resolve(ROOT, rel)));
  if (missing.length > 0) {
    fail(`Faltan certificados locales requeridos: ${missing.join(', ')}`);
  }
}

function validateComposeConfig(envFile: string): void {
  const res = runCmd('docker', composeArgs(envFile, ['config', '--quiet']), true);
  if (res.status !== 0) {
    fail(`Configuración inválida en compose.yaml:\n${res.stderr.trim()}`);
  }
}

function listDeclaredServices(envFile: string): string[] {
  const res = runCmd('docker', composeArgs(envFile, ['config', '--services']), true);
  if (res.status !== 0) {
    return [];
  }
  return res.stdout
    .split(/\r?\n/)
    .map((line) => line.trim())
    .filter(Boolean);
}

function inspectRunningServices(envFile: string): ComposeServiceRow[] {
  const res = runCmd('docker', composeArgs(envFile, ['ps', '--format', 'json']), true);
  if (res.status !== 0 || !res.stdout.trim()) {
    return [];
  }
  const trimmed = res.stdout.trim();
  const rows: ComposeServiceRow[] = [];
  if (trimmed.startsWith('[')) {
    const parsed = JSON.parse(trimmed) as ComposeServiceRow[];
    return parsed.filter((r) => Boolean(r.Service));
  }
  for (const line of trimmed.split(/\r?\n/)) {
    const clean = line.trim();
    if (!clean) continue;
    try {
      const item = JSON.parse(clean) as ComposeServiceRow;
      if (item.Service) rows.push(item);
    } catch {
      continue;
    }
  }
  return rows;
}

function isPortOpen(port: number): Promise<boolean> {
  return new Promise((done) => {
    const sock = createConnection({ host: '127.0.0.1', port });
    const finish = (open: boolean) => {
      sock.destroy();
      done(open);
    };
    sock.setTimeout(500);
    sock.once('connect', () => finish(true));
    sock.once('timeout', () => finish(false));
    sock.once('error', () => finish(false));
  });
}

async function ensureEdgePortsFree(alreadyRunning: boolean): Promise<void> {
  if (alreadyRunning) return;
  const busy: number[] = [];
  for (const port of [80, 443]) {
    if (await isPortOpen(port)) busy.push(port);
  }
  if (busy.length > 0) {
    fail(`Los puertos locales ${busy.join(', ')} ya están ocupados por otro proceso.`);
  }
}

function httpsGet(path: string): Promise<{ status: number; body: string }> {
  return new Promise((resolvePromise, rejectPromise) => {
    const req = httpsRequest(
      {
        host: '127.0.0.1',
        port: 443,
        path,
        method: 'GET',
        servername: PUBLIC_HOST,
        rejectUnauthorized: false,
        timeout: 10000,
        headers: {
          Host: PUBLIC_HOST,
          'User-Agent': 'TankSightDev/1.0'
        }
      },
      (res) => {
        const chunks: Buffer[] = [];
        res.on('data', (chunk: Buffer) => chunks.push(chunk));
        res.on('end', () => {
          resolvePromise({
            status: res.statusCode ?? 0,
            body: Buffer.concat(chunks).toString('utf8')
          });
        });
      }
    );
    req.on('timeout', () => req.destroy(new Error('timeout')));
    req.on('error', rejectPromise);
    req.end();
  });
}

async function runHealthchecks(): Promise<boolean> {
  const targets = [
    { path: '/', checkPublicContract: false },
    { path: '/api/v1/public/overview', checkPublicContract: true },
    { path: '/data/santo-tome-aqueduct.json', checkPublicContract: false }
  ];

  console.log('\nHealthchecks HTTPS:');
  let okAll = true;
  const results: HealthCheckResult[] = [];

  for (const target of targets) {
    try {
      const { status, body } = await httpsGet(target.path);
      if (status !== 200) {
        okAll = false;
        results.push({ path: target.path, ok: false, detail: `HTTP ${status}` });
        continue;
      }
      if (target.checkPublicContract) {
        const leaked = FORBIDDEN_PUBLIC_KEYS.filter((k) => body.includes(k));
        if (leaked.length > 0) {
          okAll = false;
          results.push({ path: target.path, ok: false, detail: `fuga privada: ${leaked.join(', ')}` });
          continue;
        }
        const parsed = JSON.parse(body) as { tanks?: unknown[]; zones?: unknown[] };
        results.push({
          path: target.path,
          ok: true,
          detail: `HTTP 200 (${parsed.tanks?.length ?? 0} tanques, ${parsed.zones?.length ?? 0} sectores, sin telemetría privada)`
        });
      } else {
        results.push({ path: target.path, ok: true, detail: 'HTTP 200' });
      }
    } catch (err) {
      okAll = false;
      const reason = err instanceof Error ? err.message : String(err);
      results.push({ path: target.path, ok: false, detail: reason });
    }
  }

  for (const r of results) {
    const tag = r.ok ? '[OK]  ' : '[FAIL]';
    console.log(`  ${tag} ${PUBLIC_URL}${r.path} -> ${r.detail}`);
  }
  return okAll;
}

function printStatusAndStats(envFile: string): void {
  console.log('\nEstado de contenedores:');
  runCmd('docker', composeArgs(envFile, ['ps', '--format', 'table {{.Service}}\t{{.Status}}\t{{.Ports}}']));

  const idsRes = runCmd('docker', composeArgs(envFile, ['ps', '-q']), true);
  const ids = idsRes.stdout
    .split(/\r?\n/)
    .map((l) => l.trim())
    .filter(Boolean);
  if (ids.length === 0) return;

  console.log('\nUso de CPU / RAM vs límites:');
  const statsRes = runCmd(
    'docker',
    ['stats', '--no-stream', '--format', 'table {{.Name}}\t{{.CPUPerc}}\t{{.MemUsage}}\t{{.MemPerc}}', ...ids],
    true
  );
  if (statsRes.status === 0 && statsRes.stdout.trim()) {
    console.log(statsRes.stdout.trimEnd());
    for (const line of statsRes.stdout.split(/\r?\n/).slice(1)) {
      const match = line.match(/^(\S+)\s+.*\s+([\d.]+)%$/);
      if (match && Number(match[2]) >= 85) {
        console.log(`  [AVISO] ${match[1]} está al ${match[2]}% de su límite de memoria.`);
      }
    }
  }
}

function printSummary(): void {
  console.log(`
Portal QA listo:
  URL: ${PUBLIC_URL} (solo Traefik publica 127.0.0.1:80/443; servicios internos aislados)

Cuentas demo (claves definidas en .env.example / .env):
  Titular de servicio : citizen@tanksight.localhost  -> DEMO_CITIZEN_PASSWORD (/citizen)
  Operación           : operator@tanksight.localhost -> DEMO_OPERATOR_PASSWORD (/operator)
  Equipo de campo     : crew@tanksight.localhost     -> DEMO_CREW_PASSWORD (/crew)
  Administración      : admin@tanksight.localhost    -> DEMO_ADMIN_PASSWORD (/admin)

Comandos opcionales:
  bun run build | check | logs [servicio] | down | reset
`);
}

function detectGap(declared: string[], rows: ComposeServiceRow[]): {
  allHealthy: boolean;
  traefikRunning: boolean;
  missing: string[];
  unhealthy: string[];
} {
  const byName = new Map(rows.map((r) => [r.Service, r]));
  const missing: string[] = [];
  const unhealthy: string[] = [];
  for (const svc of declared) {
    const row = byName.get(svc);
    if (!row || row.State !== 'running') {
      missing.push(svc);
    } else if (row.Health && row.Health !== 'healthy') {
      unhealthy.push(`${svc} (${row.Health})`);
    }
  }
  const traefikRow = byName.get('traefik');
  return {
    allHealthy: declared.length > 0 && missing.length === 0 && unhealthy.length === 0,
    traefikRunning: Boolean(traefikRow && traefikRow.State === 'running'),
    missing,
    unhealthy
  };
}

function parseCliArgs(argv: string[]): {
  command: string;
  envFile: string | null;
  yes: boolean;
  rest: string[];
} {
  let envFile: string | null = null;
  let yes = false;
  const positional: string[] = [];
  for (let i = 0; i < argv.length; i += 1) {
    const arg = argv[i];
    if (arg === '--env-file' && i + 1 < argv.length) {
      envFile = argv[i + 1];
      i += 1;
    } else if (arg.startsWith('--env-file=')) {
      envFile = arg.slice('--env-file='.length);
    } else if (arg === '--yes' || arg === '-y') {
      yes = true;
    } else {
      positional.push(arg);
    }
  }
  const command = positional[0] ?? 'auto';
  return { command, envFile, yes, rest: positional.slice(1) };
}

async function main(): Promise<void> {
  const parsed = parseCliArgs(process.argv.slice(2));
  ensureDocker();
  const envFile = ensureEnvFile(parsed.envFile);

  if (parsed.command === 'down') {
    const res = runCmd('docker', composeArgs(envFile, ['down', '--remove-orphans']));
    process.exit(res.status);
  }

  if (parsed.command === 'reset') {
    if (!parsed.yes) {
      const rl = createInterface({ input: stdin, output: stdout });
      const answer = (
        await rl.question('Esto borrará los volúmenes locales (BDs, reclamos, sesiones). ¿Continuar? [s/N]: ')
      )
        .trim()
        .toLowerCase();
      rl.close();
      if (!['s', 'si', 'sí', 'y', 'yes'].includes(answer)) {
        console.log('Operación cancelada.');
        return;
      }
    }
    const res = runCmd('docker', composeArgs(envFile, ['down', '-v', '--remove-orphans']));
    process.exit(res.status);
  }

  if (parsed.command === 'logs') {
    const res = runCmd('docker', composeArgs(envFile, ['logs', '-f', '--tail', '100', ...parsed.rest]));
    process.exit(res.status);
  }

  ensureCerts();
  validateComposeConfig(envFile);
  const declared = listDeclaredServices(envFile);
  const rows = inspectRunningServices(envFile);
  const state = detectGap(declared, rows);

  if (parsed.command === 'check') {
    console.log(`Servicios activos: ${rows.length}/${declared.length}`);
    if (state.missing.length > 0) console.log(`  Detenidos/ausentes: ${state.missing.join(', ')}`);
    if (state.unhealthy.length > 0) console.log(`  No saludables: ${state.unhealthy.join(', ')}`);
    const ok = await runHealthchecks();
    printStatusAndStats(envFile);
    if (!ok || !state.allHealthy) process.exit(1);
    return;
  }

  if (parsed.command === 'build') {
    console.log('Reconstruyendo imágenes y levantando el entorno completo...');
    const res = runCmd('docker', composeArgs(envFile, ['up', '-d', '--build', '--wait']));
    if (res.status !== 0) process.exit(res.status);
  } else if (parsed.command === 'auto' || parsed.command === 'up') {
    if (state.allHealthy) {
      console.log(`Autodetección: los ${declared.length} servicios ya están activos y saludables.`);
    } else {
      await ensureEdgePortsFree(state.traefikRunning);
      if (rows.length === 0) {
        console.log('Autodetección: no hay contenedores levantados. Iniciando todo el stack...');
      } else {
        const detail = [
          state.missing.length > 0 ? `faltan: ${state.missing.join(', ')}` : '',
          state.unhealthy.length > 0 ? `no saludables: ${state.unhealthy.join(', ')}` : ''
        ]
          .filter(Boolean)
          .join(' | ');
        console.log(`Autodetección: recuperando entorno (${detail})...`);
      }
      const res = runCmd('docker', composeArgs(envFile, ['up', '-d', '--wait']));
      if (res.status !== 0) process.exit(res.status);
    }
  } else {
    fail(`Comando no reconocido: ${parsed.command}. Usá: bun run [dev|build|check|logs|down|reset]`);
  }

  const healthy = await runHealthchecks();
  printStatusAndStats(envFile);
  if (!healthy) {
    fail('Uno o más healthchecks HTTPS fallaron. Revisá logs con: bun run logs');
  }
  printSummary();
}

void main();
