import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import http from 'node:http';
import test from 'node:test';
import pino from 'pino';
import WebSocket from 'ws';
import { AutomationEngine } from '../src/automationEngine.js';
import { createDatabase } from '../src/db.js';
import { createApp } from '../src/server.js';
import { RealtimeHub } from '../src/wsServer.js';

const silentLogger = pino({ level: 'silent' });

function createTestServer() {
  const db = createDatabase(':memory:');
  const config = {
    jwtSecret: crypto.randomBytes(32).toString('hex'),
    sessionEncryptionKey: crypto.randomBytes(32),
    allowedOrigins: [],
  };

  let hub = null;
  let connected = true;
  const sentMessages = [];

  const mockWhatsAppManager = {
    getStatus: (userId) => ({
      status: connected ? 'connected' : 'disconnected',
      phoneNumber: userId === 'u1' ? '15550001' : '',
      pairingCode: '',
      qrCode: '',
      hasSavedSession: true,
    }),
    isConnected: () => connected,
    listChats: async () => [{ jid: '15551234567@s.whatsapp.net', name: 'Test Contact', isGroup: false }],
    sendTextMessage: async (userId, jid, text) => {
      sentMessages.push({ userId, jid, text });
    },
  };

  const automationEngine = new AutomationEngine({
    db,
    logger: silentLogger,
    sendMessageFn: (userId, jid, text) => mockWhatsAppManager.sendTextMessage(userId, jid, text),
    isConnectedFn: (userId) => mockWhatsAppManager.isConnected(userId),
    onStateChange: (userId, state) => {
      hub?.broadcastToUser(userId, { type: 'automation:state', payload: state });
    },
  });

  const app = createApp({
    db,
    config,
    logger: silentLogger,
    whatsappManager: mockWhatsAppManager,
    automationEngine,
  });
  const server = http.createServer(app);
  hub = new RealtimeHub({
    server,
    jwtSecret: config.jwtSecret,
    logger: silentLogger,
    whatsappManager: mockWhatsAppManager,
    automationEngine,
  });

  return { server, db, sentMessages };
}

test('REST API auth, user isolation, automation config, and WebSocket live sync', async () => {
  const { server, db } = createTestServer();
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const port = server.address().port;
  const baseUrl = `http://127.0.0.1:${port}`;

  try {
    // 1. Register two isolated users
    const regA = await fetch(`${baseUrl}/api/auth/register`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email: 'alice@example.com', password: 'Password123!' }),
    });
    assert.equal(regA.status, 201);
    const dataA = await regA.json();
    assert.ok(dataA.token);

    const regB = await fetch(`${baseUrl}/api/auth/register`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ email: 'bob@example.com', password: 'Password123!' }),
    });
    assert.equal(regB.status, 201);
    const dataB = await regB.json();

    // 2. Unauthenticated requests are rejected
    const unauth = await fetch(`${baseUrl}/api/automation/state`);
    assert.equal(unauth.status, 401);

    // 3. Connect WebSocket for Alice and receive initial snapshot
    const wsEvents = [];
    const ws = new WebSocket(`ws://127.0.0.1:${port}/ws`, {
      headers: { Authorization: `Bearer ${dataA.token}` },
    });

    await new Promise((resolve, reject) => {
      ws.on('message', (raw) => {
        const msg = JSON.parse(raw.toString('utf8'));
        wsEvents.push(msg);
        if (msg.type === 'snapshot') resolve();
      });
      ws.on('error', reject);
    });

    assert.equal(wsEvents[0].type, 'snapshot');
    assert.equal(wsEvents[0].whatsapp.status, 'connected');

    // 4. Alice updates config via REST and receives live WebSocket update
    const statePromise = new Promise((resolve) => {
      ws.on('message', (raw) => {
        const msg = JSON.parse(raw.toString('utf8'));
        if (msg.type === 'automation:state') resolve(msg.payload);
      });
    });

    const putRes = await fetch(`${baseUrl}/api/automation/config`, {
      method: 'PUT',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${dataA.token}`,
      },
      body: JSON.stringify({
        targetJid: '15559876543',
        scriptText: 'First.\nSecond.',
        suffix: '🔥',
        delayMs: 250,
        secretKeyword: 'NinjaTrigger',
      }),
    });
    assert.equal(putRes.status, 200);
    const pushedState = await statePromise;
    assert.equal(pushedState.config.targetJid, '15559876543@s.whatsapp.net');
    assert.equal(pushedState.config.suffix, '🔥');
    assert.equal(pushedState.config.hasSecretKeyword, true);
    assert.equal(pushedState.runtime.totalMessages, 2);

    // 5. Bob's isolated state must remain clean/empty
    const bobStateRes = await fetch(`${baseUrl}/api/automation/state`, {
      headers: { Authorization: `Bearer ${dataB.token}` },
    });
    const bobState = await bobStateRes.json();
    assert.equal(bobState.config.scriptText, '');
    assert.equal(bobState.config.hasSecretKeyword, false);

    ws.close();
  } finally {
    await new Promise((resolve) => server.close(resolve));
    db.close();
  }
});
