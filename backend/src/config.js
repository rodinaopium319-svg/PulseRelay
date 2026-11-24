import crypto from 'node:crypto';
import path from 'node:path';
import dotenv from 'dotenv';

dotenv.config();

const isProd = process.env.NODE_ENV === 'production';

function resolveSecret(envName, minBytes = 32) {
  const raw = process.env[envName]?.trim();
  if (raw && raw.length >= 32) {
    return raw;
  }
  if (isProd) {
    throw new Error(`${envName} must be set (at least 32 characters) in production mode.`);
  }
  return crypto.randomBytes(minBytes).toString('hex');
}

export const config = {
  port: Number(process.env.PORT || 8080),
  host: process.env.HOST || '0.0.0.0',
  logLevel: process.env.LOG_LEVEL || 'info',
  jwtSecret: resolveSecret('JWT_SECRET', 32),
  sessionEncryptionKey: crypto
    .createHash('sha256')
    .update(resolveSecret('SESSION_ENCRYPTION_KEY', 32))
    .digest(),
  dbPath: path.resolve(process.env.DB_PATH || './data/pulserelay.db'),
  allowedOrigins: (process.env.ALLOWED_ORIGINS || '')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean),
};
