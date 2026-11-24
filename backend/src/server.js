import crypto from 'node:crypto';
import express from 'express';
import rateLimit from 'express-rate-limit';
import helmet from 'helmet';
import jwt from 'jsonwebtoken';
import { z } from 'zod';
import { hashPassword, verifyPassword } from './crypto.js';

const AuthSchema = z.object({
  email: z.string().email().max(180).transform((v) => v.trim().toLowerCase()),
  password: z.string().min(8).max(128),
});

const PairingCodeSchema = z.object({
  phoneNumber: z.string().min(7).max(24),
});

const ConfigUpdateSchema = z.object({
  targetJid: z.string().max(120).optional(),
  scriptText: z.string().max(100000).optional(),
  suffix: z.string().max(120).optional(),
  delayMs: z.number().int().min(0).max(3600000).optional(),
  secretKeyword: z.string().max(256).optional(),
  caseSensitive: z.boolean().optional(),
  allowSelfTrigger: z.boolean().optional(),
  allowTargetChatTrigger: z.boolean().optional(),
  authorizedSenders: z.array(z.string().max(120)).max(50).optional(),
});

export function createApp({ db, config, logger, whatsappManager, automationEngine }) {
  const app = express();
  app.set('trust proxy', 1);
  app.use(helmet());
  app.use(express.json({ limit: '256kb' }));

  if (config.allowedOrigins.length > 0) {
    app.use((req, res, next) => {
      const origin = req.headers.origin;
      if (origin && config.allowedOrigins.includes(origin)) {
        res.setHeader('Access-Control-Allow-Origin', origin);
        res.setHeader('Vary', 'Origin');
        res.setHeader('Access-Control-Allow-Headers', 'Authorization, Content-Type');
        res.setHeader('Access-Control-Allow-Methods', 'GET, POST, PUT, DELETE, OPTIONS');
      }
      if (req.method === 'OPTIONS') {
        return res.status(204).end();
      }
      next();
    });
  }

  const authLimiter = rateLimit({
    windowMs: 15 * 60 * 1000,
    max: 30,
    standardHeaders: true,
    legacyHeaders: false,
    message: { error: 'Too many authentication attempts. Try again later.' },
  });

  const pairingLimiter = rateLimit({
    windowMs: 5 * 60 * 1000,
    max: 10,
    standardHeaders: true,
    legacyHeaders: false,
    message: { error: 'Too many pairing requests. Wait a few minutes.' },
  });

  function signUserToken(user) {
    return jwt.sign({ sub: user.id, email: user.email }, config.jwtSecret, {
      expiresIn: '30d',
    });
  }

  function requireAuth(req, res, next) {
    const header = req.headers.authorization || '';
    if (!header.startsWith('Bearer ')) {
      return res.status(401).json({ error: 'Missing bearer token' });
    }
    const token = header.slice(7).trim();
    try {
      const decoded = jwt.verify(token, config.jwtSecret);
      const user = db.prepare(`SELECT id, email FROM users WHERE id = ?`).get(decoded.sub);
      if (!user) {
        return res.status(401).json({ error: 'User account no longer exists' });
      }
      req.user = user;
      next();
    } catch {
      return res.status(401).json({ error: 'Invalid or expired token' });
    }
  }

  app.get('/api/health', (_req, res) => {
    res.json({ ok: true, service: 'pulserelay-backend', ts: Date.now() });
  });

  app.post('/api/auth/register', authLimiter, (req, res) => {
    const parsed = AuthSchema.safeParse(req.body);
    if (!parsed.success) {
      return res.status(400).json({ error: 'Valid email and password (8+ chars) required.' });
    }
    const { email, password } = parsed.data;
    const existing = db.prepare(`SELECT id FROM users WHERE email = ?`).get(email);
    if (existing) {
      return res.status(409).json({ error: 'An account with this email already exists.' });
    }

    const userId = crypto.randomUUID();
    const passwordHash = hashPassword(password);
    db.prepare(`INSERT INTO users (id, email, password_hash, created_at) VALUES (?, ?, ?, ?)`).run(
      userId,
      email,
      passwordHash,
      Date.now()
    );
    automationEngine.ensureUserRows(userId);

    const token = signUserToken({ id: userId, email });
    res.status(201).json({ token, user: { id: userId, email } });
  });

  app.post('/api/auth/login', authLimiter, (req, res) => {
    const parsed = AuthSchema.safeParse(req.body);
    if (!parsed.success) {
      return res.status(400).json({ error: 'Valid email and password required.' });
    }
    const { email, password } = parsed.data;
    const user = db
      .prepare(`SELECT id, email, password_hash FROM users WHERE email = ?`)
      .get(email);

    if (!user || !verifyPassword(password, user.password_hash)) {
      return res.status(401).json({ error: 'Invalid email or password.' });
    }

    automationEngine.ensureUserRows(user.id);
    const token = signUserToken(user);
    res.json({ token, user: { id: user.id, email: user.email } });
  });

  app.get('/api/auth/me', requireAuth, (req, res) => {
    res.json({ user: req.user });
  });

  // WhatsApp connection endpoints
  app.get('/api/whatsapp/status', requireAuth, (req, res) => {
    res.json(whatsappManager.getStatus(req.user.id));
  });

  app.post('/api/whatsapp/connect', requireAuth, async (req, res) => {
    try {
      const status = await whatsappManager.connect(req.user.id);
      res.json(status);
    } catch (err) {
      logger.error({ userId: req.user.id, err: err.message }, 'Connect error');
      res.status(500).json({ error: err.message || 'Failed to initiate WhatsApp connection' });
    }
  });

  app.post('/api/whatsapp/pairing-code', requireAuth, pairingLimiter, async (req, res) => {
    const parsed = PairingCodeSchema.safeParse(req.body);
    if (!parsed.success) {
      return res.status(400).json({ error: 'Enter a valid phone number with country code.' });
    }
    try {
      const result = await whatsappManager.requestPairingCode(
        req.user.id,
        parsed.data.phoneNumber
      );
      res.json(result);
    } catch (err) {
      logger.error({ userId: req.user.id, err: err.message }, 'Pairing code error');
      res.status(400).json({ error: err.message || 'Failed to generate pairing code' });
    }
  });

  app.post('/api/whatsapp/disconnect', requireAuth, async (req, res) => {
    try {
      automationEngine.stop(req.user.id);
      const status = await whatsappManager.disconnect(req.user.id, { clearSession: true });
      res.json(status);
    } catch (err) {
      res.status(500).json({ error: err.message || 'Failed to disconnect' });
    }
  });

  app.get('/api/whatsapp/chats', requireAuth, async (req, res) => {
    try {
      const chats = await whatsappManager.listChats(req.user.id);
      res.json({ chats });
    } catch (err) {
      res.status(500).json({ error: err.message || 'Failed to load chats' });
    }
  });

  // Automation control endpoints
  app.get('/api/automation/state', requireAuth, (req, res) => {
    res.json(automationEngine.getFullState(req.user.id));
  });

  app.put('/api/automation/config', requireAuth, (req, res) => {
    const parsed = ConfigUpdateSchema.safeParse(req.body);
    if (!parsed.success) {
      return res.status(400).json({ error: 'Invalid automation configuration payload.' });
    }
    const state = automationEngine.updateConfig(req.user.id, parsed.data);
    res.json(state);
  });

  app.post('/api/automation/start', requireAuth, (req, res) => {
    try {
      const state = automationEngine.start(req.user.id);
      res.json(state);
    } catch (err) {
      res.status(400).json({ error: err.message });
    }
  });

  app.post('/api/automation/pause', requireAuth, (req, res) => {
    const state = automationEngine.pause(req.user.id);
    res.json(state);
  });

  app.post('/api/automation/stop', requireAuth, (req, res) => {
    const state = automationEngine.stop(req.user.id);
    res.json(state);
  });

  app.use((err, _req, res, _next) => {
    logger.error({ err: err.message }, 'Unhandled server error');
    res.status(500).json({ error: 'Internal server error' });
  });

  return app;
}
