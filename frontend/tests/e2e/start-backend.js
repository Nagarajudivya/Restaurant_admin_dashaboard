// Started by Playwright. Runs the real backend with an empty database that is thrown away afterwards.
import { execFileSync, spawn } from 'node:child_process'
import { randomBytes } from 'node:crypto'
import { readdirSync } from 'node:fs'
import { join } from 'node:path'
import { ADMIN, BACKEND_PORT, DATABASE_PORT, URL } from './ports.js'

const DATABASE = 'restaurantqr-e2e'
const backend = join(import.meta.dirname, '../../../backend')
const buildDir = join(backend, 'target-e2e')
const docker = (...args) => execFileSync('docker', args, { stdio: ['ignore', 'pipe', 'pipe'] })

let app
let stopping = false
function stop(code) {
  if (stopping) return
  stopping = true
  app?.kill()
  try {
    docker('rm', '-f', '-v', DATABASE)
  } finally {
    process.exit(code)
  }
}
process.on('SIGTERM', () => stop(0))
process.on('SIGINT', () => stop(0))

/** Unlike execFileSync, this lets the script react to a stop signal while Maven is running. */
const run = (command, args, options) =>
  new Promise((resolve, reject) => {
    spawn(command, args, { stdio: 'inherit', ...options })
      .on('error', reject)
      .on('exit', (code) => (code === 0 ? resolve() : reject(new Error(`${command} failed`))))
  })

try {
  docker('rm', '-f', '-v', DATABASE) // left over if an earlier run was killed
  docker(
    'run', '-d', '--name', DATABASE, '-p', `127.0.0.1:${DATABASE_PORT}:5432`,
    '-e', 'POSTGRES_PASSWORD=e2e', '-e', 'POSTGRES_DB=e2e', 'postgres:18-alpine',
  )
  await run('mvn', ['-q', '-B', 'package', '-DskipTests', '-DbuildDir=target-e2e'], { cwd: backend })
  for (let attempt = 0; ; attempt += 1) {
    try {
      docker('exec', DATABASE, 'pg_isready', '-h', '127.0.0.1', '-U', 'postgres')
      break
    } catch (e) {
      if (attempt > 60) throw e
      await new Promise((resolve) => setTimeout(resolve, 500))
    }
  }

  const jar = readdirSync(buildDir).find((name) => name.endsWith('.jar'))
  app = spawn('java', ['-jar', jar], {
    cwd: buildDir, // not the backend folder, so the real .env is never read
    stdio: 'inherit',
    env: {
      PATH: process.env.PATH,
      HOME: process.env.HOME,
      SERVER_PORT: String(BACKEND_PORT),
      DB_URL: `jdbc:postgresql://localhost:${DATABASE_PORT}/e2e`,
      DB_USERNAME: 'postgres',
      DB_PASSWORD: 'e2e',
      JWT_SECRET: randomBytes(32).toString('hex'),
      APP_PUBLIC_BASE_URL: URL,
      SUPER_ADMIN_EMAIL: ADMIN.email,
      SUPER_ADMIN_PASSWORD: ADMIN.password,
      AUTH_ATTEMPTS_PER_MINUTE: '1000', // all tests share one address
      APP_SECURITY_REFRESH_COOKIE_SECURE: 'false', // the tests use plain HTTP
      LOGGING_LEVEL_ROOT: 'WARN',
    },
  })
  app.on('exit', (code) => stop(code ?? 1))
} catch (e) {
  console.error(e.message)
  stop(1)
}
