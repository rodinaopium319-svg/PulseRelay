import crypto from 'node:crypto';

const SCRYPT_KEYLEN = 64;

export function hashPassword(password) {
  const salt = crypto.randomBytes(16).toString('hex');
  const derived = crypto.scryptSync(password, salt, SCRYPT_KEYLEN).toString('hex');
  return `${salt}:${derived}`;
}

export function verifyPassword(password, storedHash) {
  if (!storedHash || !storedHash.includes(':')) return false;
  const [salt, keyHex] = storedHash.split(':');
  const expected = Buffer.from(keyHex, 'hex');
  const actual = crypto.scryptSync(password, salt, SCRYPT_KEYLEN);
  if (expected.length !== actual.length) return false;
  return crypto.timingSafeEqual(expected, actual);
}

/**
 * Derives two non-reversible scrypt hashes (exact & lowercase) for the silent
 * control keyword so plaintext keywords are never persisted in SQLite.
 */
export function hashControlKeyword(keyword) {
  const salt = crypto.randomBytes(16).toString('hex');
  const exactHash = crypto.scryptSync(keyword, salt, SCRYPT_KEYLEN).toString('hex');
  const lowerHash = crypto.scryptSync(keyword.toLowerCase(), salt, SCRYPT_KEYLEN).toString('hex');
  return { salt, exactHash, lowerHash };
}

export function verifyControlKeyword(candidate, configRow) {
  if (!candidate || !configRow?.keyword_salt) return false;
  const targetHex = configRow.case_sensitive
    ? configRow.keyword_hash_exact
    : configRow.keyword_hash_lower;
  if (!targetHex) return false;

  const normalized = configRow.case_sensitive ? candidate : candidate.toLowerCase();
  const expected = Buffer.from(targetHex, 'hex');
  const actual = crypto.scryptSync(normalized, configRow.keyword_salt, SCRYPT_KEYLEN);
  if (expected.length !== actual.length) return false;
  return crypto.timingSafeEqual(expected, actual);
}

export function encryptString(plaintext, keyBuffer) {
  const iv = crypto.randomBytes(12);
  const cipher = crypto.createCipheriv('aes-256-gcm', keyBuffer, iv);
  const encrypted = Buffer.concat([cipher.update(plaintext, 'utf8'), cipher.final()]);
  const authTag = cipher.getAuthTag();
  return Buffer.concat([iv, authTag, encrypted]).toString('base64');
}

export function decryptString(ciphertextBase64, keyBuffer) {
  const buf = Buffer.from(ciphertextBase64, 'base64');
  const iv = buf.subarray(0, 12);
  const authTag = buf.subarray(12, 28);
  const encrypted = buf.subarray(28);
  const decipher = crypto.createDecipheriv('aes-256-gcm', keyBuffer, iv);
  decipher.setAuthTag(authTag);
  return Buffer.concat([decipher.update(encrypted), decipher.final()]).toString('utf8');
}
