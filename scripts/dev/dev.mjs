#!/usr/bin/env node
/**
 * 云枢智学本地开发服务管理脚本。
 *
 * 用法：
 *   node scripts/dev/dev.mjs start    启动 Docker、后端、学员端、管理端
 *   node scripts/dev/dev.mjs stop     停止由本脚本启动的进程
 *   node scripts/dev/dev.mjs restart  重启
 *   node scripts/dev/dev.mjs status   查看端口和 PID 状态
 *
 * Windows 下可直接双击 scripts/dev/start-dev.bat / stop-dev.bat。
 */
import fs from 'node:fs';
import net from 'node:net';
import path from 'node:path';
import { spawn, spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(__dirname, '../..');
const BACKEND_DIR = path.join(ROOT, 'backend');
const FRONTEND_DIR = path.join(ROOT, 'frontend');
const STUDENT_APP_DIR = path.join(FRONTEND_DIR, 'apps', 'student-web');
const ADMIN_APP_DIR = path.join(FRONTEND_DIR, 'apps', 'admin-web');
const LOG_DIR = path.join(ROOT, 'logs', 'dev');
const PID_FILE = path.join(__dirname, '.dev-pids.json');
const JAR_FILE = path.join(BACKEND_DIR, 'target', 'yunshu-zhixue-backend.jar');
const ENV_FILE = path.join(ROOT, '.env');

const COMMAND = process.argv[2] || 'start';

function log(message) {
  console.log(message);
}

function fail(message) {
  console.error(`\n[失败] ${message}\n`);
  process.exit(1);
}

function sleep(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

function readEnvFile() {
  if (!fs.existsSync(ENV_FILE)) {
    fail(`未找到 .env 文件。请先复制 .env.example 为 .env，并填写数据库/Redis 等密码。`);
  }
  const env = {};
  for (const line of fs.readFileSync(ENV_FILE, 'utf8').split(/\r?\n/)) {
    const trimmed = line.trim();
    if (!trimmed || trimmed.startsWith('#')) continue;
    const index = trimmed.indexOf('=');
    if (index <= 0) continue;
    const key = trimmed.slice(0, index).trim();
    let value = trimmed.slice(index + 1).trim();
    if (
      (value.startsWith('"') && value.endsWith('"')) ||
      (value.startsWith("'") && value.endsWith("'"))
    ) {
      value = value.slice(1, -1);
    }
    env[key] = value;
  }
  return env;
}

function isAlive(pid) {
  try {
    process.kill(pid, 0);
    return true;
  } catch {
    return false;
  }
}

function readPids() {
  try {
    return JSON.parse(fs.readFileSync(PID_FILE, 'utf8'));
  } catch {
    return [];
  }
}

function writePids(items) {
  fs.writeFileSync(PID_FILE, JSON.stringify(items, null, 2));
}

function clearPids() {
  try {
    fs.unlinkSync(PID_FILE);
  } catch {
    // ignore
  }
}

function isPortOpen(port) {
  return new Promise((resolve) => {
    const socket = net.connect({ host: 'localhost', port });
    const done = (value) => {
      socket.destroy();
      resolve(value);
    };
    socket.setTimeout(800);
    socket.once('connect', () => done(true));
    socket.once('timeout', () => done(false));
    socket.once('error', () => done(false));
  });
}

function waitForHttp(url, name, timeoutMs = 120000) {
  return new Promise((resolve, reject) => {
    const started = Date.now();
    const check = async () => {
      if (Date.now() - started > timeoutMs) {
        reject(new Error(`${name} 启动超时（${url}）`));
        return;
      }
      try {
        const response = await fetch(url, { signal: AbortSignal.timeout(2000) });
        if (response.ok) {
          resolve();
          return;
        }
      } catch {
        // 继续等待
      }
      setTimeout(check, 800);
    };
    void check();
  });
}

function tailLog(file, lines = 25) {
  try {
    if (!fs.existsSync(file)) return '';
    const content = fs.readFileSync(file, 'utf8').trimEnd().split(/\r?\n/);
    return content.slice(-lines).join('\n');
  } catch {
    return '';
  }
}

function newestSourceTime() {
  let newest = 0;
  const scan = (dir) => {
    if (!fs.existsSync(dir)) return;
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
      const full = path.join(dir, entry.name);
      if (entry.isDirectory()) scan(full);
      else newest = Math.max(newest, fs.statSync(full).mtimeMs);
    }
  };
  scan(path.join(BACKEND_DIR, 'src', 'main'));
  const pom = path.join(BACKEND_DIR, 'pom.xml');
  if (fs.existsSync(pom)) newest = Math.max(newest, fs.statSync(pom).mtimeMs);
  return newest;
}

function runShellCommand(command, cwd, stdio = 'inherit') {
  if (process.platform === 'win32') {
    return spawnSync(process.env.ComSpec || 'cmd.exe', ['/d', '/s', '/c', command], {
      cwd,
      stdio,
    });
  }
  return spawnSync('sh', ['-c', command], { cwd, stdio });
}

function ensureCommands() {
  const java = spawnSync('java', ['-version'], { stdio: 'ignore' });
  if (java.status !== 0) fail('未检测到 Java，请安装 JDK 17+ 并配置 PATH。');
  const corepack = runShellCommand('corepack --version', ROOT, 'ignore');
  if (corepack.status !== 0) fail('未检测到 corepack，请安装 Node.js 18+，或先执行 corepack enable。');
}

function ensureDocker() {
  const info = spawnSync('docker', ['info'], { stdio: 'ignore' });
  if (info.status !== 0) fail('Docker 未启动，请先打开 Docker Desktop。');
  log('[1/4] 启动 MySQL / Redis / MinIO ...');
  const result = spawnSync('docker', ['compose', 'up', '-d'], {
    cwd: ROOT,
    stdio: 'inherit',
  });
  if (result.status !== 0) fail('docker compose up -d 执行失败，请查看 Docker 输出。');
}

function ensureBackendJar() {
  const needBuild =
    !fs.existsSync(JAR_FILE) || fs.statSync(JAR_FILE).mtimeMs < newestSourceTime();
  if (!needBuild) return;
  log('[2/4] 检测到后端代码变更，正在构建 jar（首次可能较慢）...');
  const result = runShellCommand('mvn -q -DskipTests package', BACKEND_DIR);
  if (result.status !== 0 || !fs.existsSync(JAR_FILE)) {
    fail('后端 jar 构建失败，请手动在 backend 目录执行 mvn -DskipTests package 查看原因。');
  }
}

function startProcess(name, command, args, cwd, env, port) {
  const outFile = path.join(LOG_DIR, `${name}.log`);
  const errFile = path.join(LOG_DIR, `${name}.error.log`);
  const out = fs.openSync(outFile, 'w');
  const err = fs.openSync(errFile, 'w');
  const child = spawn(command, args, {
    cwd,
    env,
    detached: true,
    windowsHide: true,
    stdio: ['ignore', out, err],
    shell: false,
  });
  fs.closeSync(out);
  fs.closeSync(err);
  child.unref();
  return { name, pid: child.pid, port, log: outFile };
}

function viteCommand(appDir) {
  return {
    command: process.execPath,
    args: [path.join(appDir, 'node_modules', 'vite', 'bin', 'vite.js')],
  };
}

async function start() {
  const existing = readPids();
  const alive = existing.filter((item) => isAlive(item.pid));
  if (alive.length > 0) {
    log('检测到本脚本启动的服务仍在运行：');
    for (const item of alive) log(`  - ${item.name} (PID ${item.pid})`);
    log('如需重启，请执行：node scripts/dev/dev.mjs restart');
    return;
  }
  clearPids();

  for (const [name, port] of [
    ['后端', 8080],
    ['学员端', 5173],
    ['管理端', 5174],
  ]) {
    if (await isPortOpen(port)) {
      fail(`端口 ${port}（${name}）已被其他程序占用，请先关闭占用进程或运行 stop-dev.bat。`);
    }
  }

  const env = { ...process.env, ...readEnvFile() };
  ensureCommands();
  ensureDocker();
  ensureBackendJar();
  fs.mkdirSync(LOG_DIR, { recursive: true });

  log('[3/4] 启动后端 ...');
  const started = [];
  try {
    started.push(
      startProcess(
        'backend',
        'java',
        ['-jar', JAR_FILE],
        BACKEND_DIR,
        env,
        8080,
      ),
    );
    log('[4/4] 启动学员端与管理端 ...');
    const studentCommand = viteCommand(STUDENT_APP_DIR);
    const adminCommand = viteCommand(ADMIN_APP_DIR);
    started.push(
      startProcess(
        'student-web',
        studentCommand.command,
        studentCommand.args,
        STUDENT_APP_DIR,
        env,
        5173,
      ),
    );
    started.push(
      startProcess(
        'admin-web',
        adminCommand.command,
        adminCommand.args,
        ADMIN_APP_DIR,
        env,
        5174,
      ),
    );
    writePids(started);

    log('等待服务就绪 ...');
    await waitForHttp('http://localhost:8080/api/v1/public/ping', '后端');
    await waitForHttp('http://localhost:5173/', '学员端');
    await waitForHttp('http://localhost:5174/', '管理端');

    log('\n启动成功：');
    log('  学员端  http://localhost:5173/');
    log('  管理端  http://localhost:5174/');
    log('  后端    http://localhost:8080');
    log(`\n日志目录：${LOG_DIR}`);
    log('停止服务：node scripts/dev/dev.mjs stop（或双击 stop-dev.bat）');
  } catch (error) {
    log(`\n启动失败：${error.message}`);
    for (const item of started) {
      log(`\n--- ${item.name} 日志 ---`);
      log(tailLog(item.log));
    }
    log('\n请根据日志排查；已启动的进程可用 stop-dev.bat 停止。');
    process.exitCode = 1;
  }
}

function killTree(pid) {
  if (process.platform === 'win32') {
    spawnSync('taskkill', ['/PID', String(pid), '/T', '/F'], { stdio: 'ignore' });
  } else {
    try {
      process.kill(-pid, 'SIGTERM');
    } catch {
      try {
        process.kill(pid, 'SIGTERM');
      } catch {
        // ignore
      }
    }
  }
}

async function stop() {
  const items = readPids();
  if (items.length === 0) {
    log('没有找到本脚本启动的服务记录。');
    return;
  }
  for (const item of items) {
    if (isAlive(item.pid)) {
      killTree(item.pid);
      log(`已停止 ${item.name} (PID ${item.pid})`);
    }
  }
  clearPids();
  await sleep(500);
}

async function status() {
  const items = readPids();
  log('端口状态：');
  for (const [name, port] of [
    ['后端', 8080],
    ['学员端', 5173],
    ['管理端', 5174],
  ]) {
    log(`  ${name} ${port}: ${(await isPortOpen(port)) ? '运行中' : '未运行'}`);
  }
  if (items.length) {
    log('\n本脚本启动记录：');
    for (const item of items) {
      log(`  ${item.name} PID ${item.pid} ${isAlive(item.pid) ? '（运行中）' : '（已退出）'}`);
    }
  }
}

async function main() {
  if (COMMAND === 'start') {
    await start();
  } else if (COMMAND === 'stop') {
    await stop();
  } else if (COMMAND === 'restart') {
    await stop();
    await start();
  } else if (COMMAND === 'status') {
    await status();
  } else {
    log('用法：node scripts/dev/dev.mjs <start|stop|restart|status>');
    process.exitCode = 1;
  }
}

await main();
