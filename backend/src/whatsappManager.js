import makeWASocket, {
  BufferJSON,
  DisconnectReason,
  fetchLatestBaileysVersion,
  initAuthCreds,
  proto,
} from '@whiskeysockets/baileys';
import { decryptString, encryptString } from './crypto.js';

function useEncryptedSqliteAuthState(db, userId, encryptionKey) {
  const readKey = (keyId) => {
    const row = db
      .prepare(`SELECT encrypted_value FROM whatsapp_auth_state WHERE user_id = ? AND key_id = ?`)
      .get(userId, keyId);
    if (!row) return null;
    const rawJson = decryptString(row.encrypted_value, encryptionKey);
    return JSON.parse(rawJson, BufferJSON.reviver);
  };

  const writeKey = (keyId, value) => {
    const now = Date.now();
    if (value === null || value === undefined) {
      db.prepare(`DELETE FROM whatsapp_auth_state WHERE user_id = ? AND key_id = ?`).run(
        userId,
        keyId
      );
      return;
    }
    const serialized = JSON.stringify(value, BufferJSON.replacer);
    const encrypted = encryptString(serialized, encryptionKey);
    db.prepare(
      `INSERT INTO whatsapp_auth_state (user_id, key_id, encrypted_value, updated_at)
       VALUES (?, ?, ?, ?)
       ON CONFLICT(user_id, key_id) DO UPDATE SET
         encrypted_value = excluded.encrypted_value,
         updated_at = excluded.updated_at`
    ).run(userId, keyId, encrypted, now);
  };

  const creds = readKey('creds') || initAuthCreds();

  return {
    state: {
      creds,
      keys: {
        get: async (type, ids) => {
          const data = {};
          for (const id of ids) {
            const val = readKey(`${type}-${id}`);
            if (val) {
              data[id] =
                type === 'app-state-sync-key'
                  ? proto.Message.AppStateSyncKeyData.fromObject(val)
                  : val;
            }
          }
          return data;
        },
        set: async (data) => {
          db.transaction(() => {
            for (const category of Object.keys(data)) {
              for (const id of Object.keys(data[category])) {
                writeKey(`${category}-${id}`, data[category][id]);
              }
            }
          })();
        },
      },
    },
    saveCreds: async () => {
      writeKey('creds', creds);
    },
    clearAll: () => {
      db.prepare(`DELETE FROM whatsapp_auth_state WHERE user_id = ?`).run(userId);
    },
  };
}

export class WhatsAppManager {
  constructor({ db, encryptionKey, logger, onStatusChange, onPairingCode, onQrCode, onIncomingMessage, onConnectionLost }) {
    this.db = db;
    this.encryptionKey = encryptionKey;
    this.logger = logger;
    this.onStatusChange = onStatusChange || (() => {});
    this.onPairingCode = onPairingCode || (() => {});
    this.onQrCode = onQrCode || (() => {});
    this.onIncomingMessage = onIncomingMessage || (() => {});
    this.onConnectionLost = onConnectionLost || (() => {});
    this.sessions = new Map();
  }

  getOrCreateSession(userId) {
    let session = this.sessions.get(userId);
    if (!session) {
      session = {
        sock: null,
        status: 'disconnected',
        phoneNumber: '',
        pairingCode: '',
        qrCode: '',
        reconnectAttempts: 0,
        reconnectTimer: null,
        intentionalDisconnect: false,
        chats: new Map(),
      };
      this.sessions.set(userId, session);
    }
    return session;
  }

  getStatus(userId) {
    const s = this.getOrCreateSession(userId);
    const hasSavedCreds = Boolean(
      this.db
        .prepare(`SELECT 1 FROM whatsapp_auth_state WHERE user_id = ? AND key_id = 'creds'`)
        .get(userId)
    );
    return {
      status: s.status,
      phoneNumber: s.phoneNumber,
      pairingCode: s.pairingCode,
      qrCode: s.qrCode,
      hasSavedSession: hasSavedCreds,
    };
  }

  isConnected(userId) {
    return this.sessions.get(userId)?.status === 'connected';
  }

  setStatus(userId, status) {
    const s = this.getOrCreateSession(userId);
    s.status = status;
    this.onStatusChange(userId, this.getStatus(userId));
  }

  async restoreSavedSessions() {
    const rows = this.db
      .prepare(`SELECT DISTINCT user_id FROM whatsapp_auth_state WHERE key_id = 'creds'`)
      .all();
    for (const row of rows) {
      try {
        await this.connect(row.user_id);
      } catch (err) {
        this.logger.warn({ userId: row.user_id, err: err.message }, 'Failed restoring WA session');
      }
    }
  }

  async connect(userId, { resetPairing = false } = {}) {
    const session = this.getOrCreateSession(userId);
    if (session.reconnectTimer) {
      clearTimeout(session.reconnectTimer);
      session.reconnectTimer = null;
    }
    if (session.sock && !resetPairing && (session.status === 'connected' || session.status === 'connecting')) {
      return this.getStatus(userId);
    }

    if (session.sock) {
      try {
        session.sock.end(undefined);
      } catch {
        // ignore close errors
      }
      session.sock = null;
    }

    session.intentionalDisconnect = false;
    session.pairingCode = '';
    session.qrCode = '';
    this.setStatus(userId, 'connecting');

    const { state, saveCreds, clearAll } = useEncryptedSqliteAuthState(
      this.db,
      userId,
      this.encryptionKey
    );
    const { version } = await fetchLatestBaileysVersion();

    const sock = makeWASocket({
      version,
      auth: state,
      logger: this.logger.child({ module: 'baileys', userId }),
      printQRInTerminal: false,
      browser: ['PulseRelay', 'Chrome', '1.0.0'],
      markOnlineOnConnect: false,
      syncFullHistory: false,
    });

    session.sock = sock;

    sock.ev.on('creds.update', saveCreds);

    sock.ev.on('chats.upsert', (chats) => {
      for (const chat of chats) {
        if (chat.id) {
          session.chats.set(chat.id, {
            jid: chat.id,
            name: chat.name || chat.id.split('@')[0],
            isGroup: chat.id.endsWith('@g.us'),
          });
        }
      }
    });

    sock.ev.on('connection.update', (update) => {
      const { connection, lastDisconnect, qr } = update;
      if (qr) {
        session.qrCode = qr;
        this.onQrCode(userId, qr);
      }

      if (connection === 'open') {
        session.reconnectAttempts = 0;
        session.pairingCode = '';
        session.qrCode = '';
        const meId = sock.user?.id || '';
        session.phoneNumber = meId.split(':')[0] || session.phoneNumber;
        this.setStatus(userId, 'connected');
      } else if (connection === 'close') {
        const statusCode = lastDisconnect?.error?.output?.statusCode;
        const loggedOut = statusCode === DisconnectReason.loggedOut;

        if (session.intentionalDisconnect || loggedOut) {
          if (loggedOut) {
            clearAll();
          }
          session.sock = null;
          session.pairingCode = '';
          session.qrCode = '';
          this.setStatus(userId, 'disconnected');
          this.onConnectionLost(userId);
        } else {
          this.setStatus(userId, 'connection_lost');
          this.onConnectionLost(userId);
          session.reconnectAttempts += 1;
          const backoffMs = Math.min(30000, 1500 * Math.pow(2, Math.min(session.reconnectAttempts, 4)));
          session.reconnectTimer = setTimeout(() => {
            this.connect(userId).catch((err) => {
              this.logger.warn({ userId, err: err.message }, 'Reconnect attempt failed');
            });
          }, backoffMs);
        }
      }
    });

    sock.ev.on('messages.upsert', ({ messages, type }) => {
      if (type !== 'notify') return;
      for (const msg of messages) {
        const remoteJid = msg.key?.remoteJid || '';
        if (remoteJid && !session.chats.has(remoteJid)) {
          session.chats.set(remoteJid, {
            jid: remoteJid,
            name: msg.pushName || remoteJid.split('@')[0],
            isGroup: remoteJid.endsWith('@g.us'),
          });
        }

        const text =
          msg.message?.conversation ||
          msg.message?.extendedTextMessage?.text ||
          msg.message?.imageMessage?.caption ||
          msg.message?.videoMessage?.caption ||
          '';

        if (text) {
          this.onIncomingMessage(userId, {
            text,
            remoteJid,
            participant: msg.key?.participant || '',
            fromMe: Boolean(msg.key?.fromMe),
          });
        }
      }
    });

    return this.getStatus(userId);
  }

  async requestPairingCode(userId, phoneNumberRaw) {
    const digits = (phoneNumberRaw || '').replace(/[^\d]/g, '');
    if (digits.length < 7 || digits.length > 15) {
      throw new Error('Enter a valid phone number including country code.');
    }

    const session = this.getOrCreateSession(userId);
    session.phoneNumber = digits;

    if (!session.sock || session.status === 'disconnected' || session.status === 'connection_lost') {
      await this.connect(userId, { resetPairing: true });
      await new Promise((resolve) => setTimeout(resolve, 1200));
    }

    if (!session.sock) {
      throw new Error('WhatsApp socket unavailable. Try connecting again.');
    }
    if (session.sock.authState?.creds?.registered) {
      throw new Error('WhatsApp account is already linked. Disconnect first to re-link.');
    }

    const rawCode = await session.sock.requestPairingCode(digits);
    const formatted =
      rawCode && rawCode.length === 8
        ? `${rawCode.slice(0, 4)}-${rawCode.slice(4)}`
        : rawCode;

    session.pairingCode = formatted;
    this.onPairingCode(userId, formatted);
    this.onStatusChange(userId, this.getStatus(userId));
    return { pairingCode: formatted, rawCode };
  }

  async disconnect(userId, { clearSession = true } = {}) {
    const session = this.getOrCreateSession(userId);
    session.intentionalDisconnect = true;
    if (session.reconnectTimer) {
      clearTimeout(session.reconnectTimer);
      session.reconnectTimer = null;
    }
    if (session.sock) {
      try {
        if (clearSession) {
          await session.sock.logout();
        } else {
          session.sock.end(undefined);
        }
      } catch {
        // ignore socket close errors
      }
      session.sock = null;
    }
    if (clearSession) {
      this.db.prepare(`DELETE FROM whatsapp_auth_state WHERE user_id = ?`).run(userId);
      session.phoneNumber = '';
    }
    session.pairingCode = '';
    session.qrCode = '';
    this.setStatus(userId, 'disconnected');
    return this.getStatus(userId);
  }

  async sendTextMessage(userId, jid, text) {
    const session = this.sessions.get(userId);
    if (!session?.sock || session.status !== 'connected') {
      throw new Error('WhatsApp connection is not active.');
    }
    await session.sock.sendMessage(jid, { text });
  }

  async listChats(userId) {
    const session = this.getOrCreateSession(userId);
    if (session.sock && session.status === 'connected') {
      try {
        const groups = await session.sock.groupFetchAllParticipating();
        for (const [jid, group] of Object.entries(groups || {})) {
          session.chats.set(jid, {
            jid,
            name: group.subject || jid,
            isGroup: true,
          });
        }
      } catch (err) {
        this.logger.warn({ userId, err: err.message }, 'Could not fetch participating groups');
      }
    }
    return Array.from(session.chats.values()).slice(0, 50);
  }
}
