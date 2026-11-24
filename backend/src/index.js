import http from 'node:http';
import pino from 'pino';
import { AutomationEngine } from './automationEngine.js';
import { config } from './config.js';
import { createDatabase } from './db.js';
import { createApp } from './server.js';
import { WhatsAppManager } from './whatsappManager.js';
import { RealtimeHub } from './wsServer.js';

const logger = pino({ level: config.logLevel });
const db = createDatabase(config.dbPath);

let realtimeHub = null;

const whatsappManager = new WhatsAppManager({
  db,
  encryptionKey: config.sessionEncryptionKey,
  logger,
  onStatusChange: (userId, status) => {
    realtimeHub?.broadcastToUser(userId, { type: 'whatsapp:status', payload: status });
  },
  onPairingCode: (userId, pairingCode) => {
    realtimeHub?.broadcastToUser(userId, { type: 'whatsapp:pairing_code', payload: { pairingCode } });
  },
  onQrCode: (userId, qrCode) => {
    realtimeHub?.broadcastToUser(userId, { type: 'whatsapp:qr', payload: { qrCode } });
  },
  onIncomingMessage: (userId, msg) => {
    automationEngine.handleIncomingMessage(userId, msg);
  },
  onConnectionLost: (userId) => {
    automationEngine.handleConnectionLost(userId);
  },
});

const automationEngine = new AutomationEngine({
  db,
  logger,
  sendMessageFn: (userId, jid, text) => whatsappManager.sendTextMessage(userId, jid, text),
  isConnectedFn: (userId) => whatsappManager.isConnected(userId),
  onStateChange: (userId, state) => {
    realtimeHub?.broadcastToUser(userId, { type: 'automation:state', payload: state });
  },
});

const app = createApp({ db, config, logger, whatsappManager, automationEngine });
const server = http.createServer(app);

realtimeHub = new RealtimeHub({
  server,
  jwtSecret: config.jwtSecret,
  logger,
  whatsappManager,
  automationEngine,
});

server.listen(config.port, config.host, async () => {
  logger.info({ host: config.host, port: config.port }, 'PulseRelay backend listening');
  await whatsappManager.restoreSavedSessions();
});

function shutdown() {
  logger.info('Shutting down PulseRelay backend...');
  server.close(() => {
    db.close();
    process.exit(0);
  });
}

process.on('SIGINT', shutdown);
process.on('SIGTERM', shutdown);
