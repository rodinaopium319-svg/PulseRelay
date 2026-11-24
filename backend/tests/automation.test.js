import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import test from 'node:test';
import pino from 'pino';
import {
  AutomationEngine,
  applySuffix,
  parseScriptSentences,
} from '../src/automationEngine.js';
import {
  decryptString,
  encryptString,
  hashControlKeyword,
  hashPassword,
  verifyControlKeyword,
  verifyPassword,
} from '../src/crypto.js';
import { createDatabase } from '../src/db.js';

const silentLogger = pino({ level: 'silent' });

function seedUser(db, userId = 'user-1') {
  db.prepare(`INSERT INTO users (id, email, password_hash, created_at) VALUES (?, ?, ?, ?)`).run(
    userId,
    `${userId}@example.com`,
    hashPassword('StrongPass123!'),
    Date.now()
  );
}

test('parseScriptSentences splits multiline and single-line sentences cleanly', () => {
  const input = `Hello everyone.\nHow are you today? Welcome back.\n\nLet's get started.`;
  const result = parseScriptSentences(input);
  assert.deepEqual(result, [
    'Hello everyone.',
    'How are you today?',
    'Welcome back.',
    "Let's get started.",
  ]);
});

test('applySuffix appends optional suffix cleanly without extra whitespace', () => {
  assert.equal(applySuffix('Hello everyone.', '🔥'), 'Hello everyone. 🔥');
  assert.equal(applySuffix('Hello everyone.', '  @everyone  '), 'Hello everyone. @everyone');
  assert.equal(applySuffix('Hello everyone.', ''), 'Hello everyone.');
});

test('crypto helpers hash passwords, hash secret keywords non-reversibly, and encrypt session payloads', () => {
  const pwHash = hashPassword('MySecurePass99');
  assert.equal(verifyPassword('MySecurePass99', pwHash), true);
  assert.equal(verifyPassword('WrongPass', pwHash), false);

  const kw = hashControlKeyword('SecretGate#1');
  const rowExact = {
    keyword_salt: kw.salt,
    keyword_hash_exact: kw.exactHash,
    keyword_hash_lower: kw.lowerHash,
    case_sensitive: 1,
  };
  assert.equal(verifyControlKeyword('SecretGate#1', rowExact), true);
  assert.equal(verifyControlKeyword('secretgate#1', rowExact), false);

  const rowInsensitive = { ...rowExact, case_sensitive: 0 };
  assert.equal(verifyControlKeyword('secretgate#1', rowInsensitive), true);

  const key = crypto.randomBytes(32);
  const cipher = encryptString(JSON.stringify({ creds: 'wa-secret' }), key);
  assert.equal(cipher.includes('wa-secret'), false);
  assert.equal(JSON.parse(decryptString(cipher, key)).creds, 'wa-secret');
});

test('AutomationEngine sends in order with suffix, preserves position on pause/resume, and stops cleanly', async () => {
  const db = createDatabase(':memory:');
  seedUser(db, 'u1');

  const sent = [];
  let connected = true;

  const engine = new AutomationEngine({
    db,
    logger: silentLogger,
    sendMessageFn: async (_userId, jid, text) => {
      sent.push({ jid, text });
    },
    isConnectedFn: () => connected,
  });

  engine.updateConfig('u1', {
    targetJid: '15551234567',
    scriptText: 'One.\nTwo.\nThree.',
    suffix: '🔥',
    delayMs: 80,
  });

  engine.start('u1');
  await new Promise((r) => setTimeout(r, 35));
  const pausedState = engine.pause('u1');

  assert.equal(pausedState.runtime.status, 'paused');
  assert.equal(sent.length, 1);
  assert.equal(sent[0].text, 'One. 🔥');
  assert.equal(pausedState.runtime.currentIndex, 1);

  // Resume from saved position (index 1 -> "Two. 🔥")
  engine.start('u1');
  await new Promise((r) => setTimeout(r, 250));
  const doneState = engine.getFullState('u1');

  assert.equal(doneState.runtime.status, 'completed');
  assert.equal(doneState.runtime.messagesSent, 3);
  assert.deepEqual(
    sent.map((m) => m.text),
    ['One. 🔥', 'Two. 🔥', 'Three. 🔥']
  );

  const stopped = engine.stop('u1');
  assert.equal(stopped.runtime.status, 'stopped');
  assert.equal(stopped.runtime.currentIndex, 0);
  assert.equal(stopped.runtime.messagesSent, 0);
  db.close();
});

test('AutomationEngine applies delayMs hot-reload immediately while running without restarting', async () => {
  const db = createDatabase(':memory:');
  seedUser(db, 'u1');
  const sentTimes = [];

  const engine = new AutomationEngine({
    db,
    logger: silentLogger,
    sendMessageFn: async (_userId, _jid, text) => {
      sentTimes.push({ text, at: Date.now() });
    },
    isConnectedFn: () => true,
  });

  engine.updateConfig('u1', {
    targetJid: '15551234567',
    scriptText: 'Msg 1.\nMsg 2.\nMsg 3.',
    delayMs: 5000,
  });

  engine.start('u1');
  await new Promise((r) => setTimeout(r, 30));
  assert.equal(sentTimes.length, 1);

  // Hot-reload delay from 5000ms down to 10ms while running
  engine.updateConfig('u1', { delayMs: 10 });
  await new Promise((r) => setTimeout(r, 120));

  assert.equal(sentTimes.length, 3);
  assert.equal(engine.getFullState('u1').runtime.status, 'completed');
  db.close();
});

test('Silent control keyword toggles START and PAUSE only for authorized senders with zero replies', async () => {
  const db = createDatabase(':memory:');
  seedUser(db, 'u1');
  const sent = [];

  const engine = new AutomationEngine({
    db,
    logger: silentLogger,
    sendMessageFn: async (_userId, _jid, text) => {
      sent.push(text);
    },
    isConnectedFn: () => true,
  });

  engine.updateConfig('u1', {
    targetJid: '15551234567',
    scriptText: 'Alpha.\nBeta.',
    delayMs: 200,
    secretKeyword: 'GoSilent99',
    caseSensitive: true,
    allowSelfTrigger: true,
    allowTargetChatTrigger: false,
  });

  // Unauthorized sender must NOT trigger automation
  const unauthResult = engine.handleIncomingMessage('u1', {
    text: 'GoSilent99',
    remoteJid: '999999999@s.whatsapp.net',
    fromMe: false,
  });
  assert.equal(unauthResult, false);
  assert.equal(engine.getFullState('u1').runtime.status, 'idle');

  // Wrong case must NOT trigger when caseSensitive=true
  const wrongCase = engine.handleIncomingMessage('u1', {
    text: 'gosilent99',
    remoteJid: '15551234567@s.whatsapp.net',
    fromMe: true,
  });
  assert.equal(wrongCase, false);

  // Authorized exact keyword starts silently (no reply added to sent)
  const started = engine.handleIncomingMessage('u1', {
    text: 'GoSilent99',
    remoteJid: '15551234567@s.whatsapp.net',
    fromMe: true,
  });
  assert.equal(started, true);
  await new Promise((r) => setTimeout(r, 40));
  assert.equal(engine.getFullState('u1').runtime.status, 'running');
  assert.deepEqual(sent, ['Alpha.']);

  // Sending same keyword again silently pauses at index 1
  const paused = engine.handleIncomingMessage('u1', {
    text: 'GoSilent99',
    remoteJid: '15551234567@s.whatsapp.net',
    fromMe: true,
  });
  assert.equal(paused, true);
  assert.equal(engine.getFullState('u1').runtime.status, 'paused');
  assert.equal(engine.getFullState('u1').runtime.currentIndex, 1);
  // Confirm NO bot reply was sent
  assert.deepEqual(sent, ['Alpha.']);
  db.close();
});
