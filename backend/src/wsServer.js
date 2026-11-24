import jwt from 'jsonwebtoken';
import { WebSocket, WebSocketServer } from 'ws';
import { z } from 'zod';

const WsInboundSchema = z.discriminatedUnion('type', [
  z.object({ type: z.literal('auth'), token: z.string().min(1) }),
  z.object({ type: z.literal('ping') }),
  z.object({
    type: z.literal('config:update'),
    payload: z.object({
      targetJid: z.string().max(120).optional(),
      scriptText: z.string().max(100000).optional(),
      suffix: z.string().max(120).optional(),
      delayMs: z.number().int().min(0).max(3600000).optional(),
      secretKeyword: z.string().max(256).optional(),
      caseSensitive: z.boolean().optional(),
      allowSelfTrigger: z.boolean().optional(),
      allowTargetChatTrigger: z.boolean().optional(),
      authorizedSenders: z.array(z.string().max(120)).max(50).optional(),
    }),
  }),
  z.object({ type: z.literal('automation:start') }),
  z.object({ type: z.literal('automation:pause') }),
  z.object({ type: z.literal('automation:stop') }),
]);

export class RealtimeHub {
  constructor({ server, jwtSecret, logger, whatsappManager, automationEngine }) {
    this.jwtSecret = jwtSecret;
    this.logger = logger;
    this.whatsappManager = whatsappManager;
    this.automationEngine = automationEngine;
    this.clientsByUser = new Map();

    this.wss = new WebSocketServer({ server, path: '/ws', maxPayload: 256 * 1024 });
    this.setup();
  }

  extractBearerToken(req) {
    const authHeader = req.headers.authorization || '';
    if (authHeader.startsWith('Bearer ')) {
      return authHeader.slice(7).trim();
    }
    return null;
  }

  verifyToken(token) {
    try {
      const payload = jwt.verify(token, this.jwtSecret);
      return payload?.sub ? String(payload.sub) : null;
    } catch {
      return null;
    }
  }

  registerClient(userId, ws) {
    let set = this.clientsByUser.get(userId);
    if (!set) {
      set = new Set();
      this.clientsByUser.set(userId, set);
    }
    set.add(ws);

    this.sendToSocket(ws, {
      type: 'snapshot',
      whatsapp: this.whatsappManager.getStatus(userId),
      automation: this.automationEngine.getFullState(userId),
    });
  }

  unregisterClient(userId, ws) {
    if (!userId) return;
    const set = this.clientsByUser.get(userId);
    if (set) {
      set.delete(ws);
      if (set.size === 0) {
        this.clientsByUser.delete(userId);
      }
    }
  }

  sendToSocket(ws, data) {
    if (ws.readyState === WebSocket.OPEN) {
      ws.send(JSON.stringify(data));
    }
  }

  broadcastToUser(userId, event) {
    const set = this.clientsByUser.get(userId);
    if (!set) return;
    const raw = JSON.stringify(event);
    for (const ws of set) {
      if (ws.readyState === WebSocket.OPEN) {
        ws.send(raw);
      }
    }
  }

  setup() {
    this.wss.on('connection', (ws, req) => {
      let authenticatedUserId = null;
      const headerToken = this.extractBearerToken(req);

      if (headerToken) {
        authenticatedUserId = this.verifyToken(headerToken);
        if (!authenticatedUserId) {
          ws.close(4001, 'Invalid token');
          return;
        }
        this.registerClient(authenticatedUserId, ws);
      }

      const authTimeout = setTimeout(() => {
        if (!authenticatedUserId) {
          ws.close(4001, 'Authentication timeout');
        }
      }, 8000);

      ws.on('message', (raw) => {
        let parsed;
        try {
          parsed = WsInboundSchema.parse(JSON.parse(raw.toString('utf8')));
        } catch {
          this.sendToSocket(ws, { type: 'error', message: 'Invalid WebSocket message format' });
          return;
        }

        if (parsed.type === 'auth') {
          const uid = this.verifyToken(parsed.token);
          if (!uid) {
            ws.close(4001, 'Invalid token');
            return;
          }
          clearTimeout(authTimeout);
          authenticatedUserId = uid;
          this.registerClient(uid, ws);
          return;
        }

        if (!authenticatedUserId) {
          ws.close(4001, 'Unauthorized');
          return;
        }

        try {
          switch (parsed.type) {
            case 'ping':
              this.sendToSocket(ws, { type: 'pong', ts: Date.now() });
              break;
            case 'config:update':
              this.automationEngine.updateConfig(authenticatedUserId, parsed.payload);
              break;
            case 'automation:start':
              this.automationEngine.start(authenticatedUserId);
              break;
            case 'automation:pause':
              this.automationEngine.pause(authenticatedUserId);
              break;
            case 'automation:stop':
              this.automationEngine.stop(authenticatedUserId);
              break;
          }
        } catch (err) {
          this.sendToSocket(ws, { type: 'error', message: err.message });
        }
      });

      ws.on('close', () => {
        clearTimeout(authTimeout);
        this.unregisterClient(authenticatedUserId, ws);
      });
    });
  }
}
