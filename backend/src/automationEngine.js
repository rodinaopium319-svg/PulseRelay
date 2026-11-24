import crypto from 'node:crypto';
import { hashControlKeyword, verifyControlKeyword } from './crypto.js';

/**
 * Splits multiline scripts and inline multi-sentence lines into individual
 * ordered messages while preserving sentence punctuation.
 */
export function parseScriptSentences(scriptText) {
  if (!scriptText || typeof scriptText !== 'string') return [];
  const lines = scriptText
    .split(/\r?\n+/)
    .map((line) => line.trim())
    .filter(Boolean);

  const sentences = [];
  for (const line of lines) {
    const parts = line
      .split(/(?<=[.!?])\s+/)
      .map((s) => s.trim())
      .filter(Boolean);
    sentences.push(...parts);
  }
  return sentences;
}

export function applySuffix(sentence, suffix) {
  const cleanSentence = (sentence ?? '').trim();
  const cleanSuffix = (suffix ?? '').trim();
  if (!cleanSuffix) return cleanSentence;
  return `${cleanSentence} ${cleanSuffix}`;
}

export function normalizeTargetJid(input) {
  const trimmed = (input ?? '').trim();
  if (!trimmed) return '';
  if (trimmed.includes('@')) return trimmed;
  const digits = trimmed.replace(/[^\d]/g, '');
  if (!digits) return '';
  return `${digits}@s.whatsapp.net`;
}

export class AutomationEngine {
  constructor({ db, logger, sendMessageFn, isConnectedFn, onStateChange }) {
    this.db = db;
    this.logger = logger;
    this.sendMessageFn = sendMessageFn;
    this.isConnectedFn = isConnectedFn;
    this.onStateChange = onStateChange || (() => {});
    this.runners = new Map();
  }

  ensureUserRows(userId) {
    const now = Date.now();
    this.db
      .prepare(
        `INSERT OR IGNORE INTO automation_configs (user_id, updated_at) VALUES (?, ?)`
      )
      .run(userId, now);
    this.db
      .prepare(
        `INSERT OR IGNORE INTO automation_runtime (user_id, updated_at) VALUES (?, ?)`
      )
      .run(userId, now);
  }

  getConfigRow(userId) {
    this.ensureUserRows(userId);
    return this.db
      .prepare(`SELECT * FROM automation_configs WHERE user_id = ?`)
      .get(userId);
  }

  getRuntimeRow(userId) {
    this.ensureUserRows(userId);
    return this.db
      .prepare(`SELECT * FROM automation_runtime WHERE user_id = ?`)
      .get(userId);
  }

  getFullState(userId) {
    const cfg = this.getConfigRow(userId);
    const rt = this.getRuntimeRow(userId);
    const sentences = parseScriptSentences(cfg.script_text);
    return {
      config: {
        targetJid: cfg.target_jid,
        scriptText: cfg.script_text,
        suffix: cfg.suffix,
        delayMs: cfg.delay_ms,
        hasSecretKeyword: Boolean(cfg.has_keyword),
        caseSensitive: Boolean(cfg.case_sensitive),
        allowSelfTrigger: Boolean(cfg.allow_self_trigger),
        allowTargetChatTrigger: Boolean(cfg.allow_target_chat_trigger),
        authorizedSenders: JSON.parse(cfg.authorized_senders_json || '[]'),
      },
      runtime: {
        status: rt.status,
        currentIndex: rt.current_index,
        messagesSent: rt.messages_sent,
        totalMessages: sentences.length,
        lastError: rt.last_error,
        updatedAt: rt.updated_at,
      },
    };
  }

  emitState(userId) {
    this.onStateChange(userId, this.getFullState(userId));
  }

  updateConfig(userId, patch) {
    this.ensureUserRows(userId);
    const current = this.getConfigRow(userId);
    const now = Date.now();

    const targetJid =
      patch.targetJid !== undefined
        ? normalizeTargetJid(patch.targetJid)
        : current.target_jid;
    const scriptText =
      patch.scriptText !== undefined ? patch.scriptText : current.script_text;
    const suffix = patch.suffix !== undefined ? patch.suffix : current.suffix;
    const delayMs =
      patch.delayMs !== undefined
        ? Math.max(0, Math.min(3600000, Math.floor(Number(patch.delayMs))))
        : current.delay_ms;
    const caseSensitive =
      patch.caseSensitive !== undefined
        ? patch.caseSensitive
          ? 1
          : 0
        : current.case_sensitive;
    const allowSelfTrigger =
      patch.allowSelfTrigger !== undefined
        ? patch.allowSelfTrigger
          ? 1
          : 0
        : current.allow_self_trigger;
    const allowTargetChatTrigger =
      patch.allowTargetChatTrigger !== undefined
        ? patch.allowTargetChatTrigger
          ? 1
          : 0
        : current.allow_target_chat_trigger;
    const authorizedSendersJson =
      patch.authorizedSenders !== undefined
        ? JSON.stringify(
            patch.authorizedSenders.map((s) => normalizeTargetJid(s)).filter(Boolean)
          )
        : current.authorized_senders_json;

    let keywordSalt = current.keyword_salt;
    let keywordHashExact = current.keyword_hash_exact;
    let keywordHashLower = current.keyword_hash_lower;
    let hasKeyword = current.has_keyword;

    if (patch.secretKeyword !== undefined) {
      if (patch.secretKeyword === '') {
        keywordSalt = null;
        keywordHashExact = null;
        keywordHashLower = null;
        hasKeyword = 0;
      } else {
        const hashed = hashControlKeyword(patch.secretKeyword);
        keywordSalt = hashed.salt;
        keywordHashExact = hashed.exactHash;
        keywordHashLower = hashed.lowerHash;
        hasKeyword = 1;
      }
    }

    this.db
      .prepare(
        `UPDATE automation_configs
         SET target_jid = ?,
             script_text = ?,
             suffix = ?,
             delay_ms = ?,
             keyword_salt = ?,
             keyword_hash_exact = ?,
             keyword_hash_lower = ?,
             has_keyword = ?,
             case_sensitive = ?,
             allow_self_trigger = ?,
             allow_target_chat_trigger = ?,
             authorized_senders_json = ?,
             updated_at = ?
         WHERE user_id = ?`
      )
      .run(
        targetJid,
        scriptText,
        suffix,
        delayMs,
        keywordSalt,
        keywordHashExact,
        keywordHashLower,
        hasKeyword,
        caseSensitive,
        allowSelfTrigger,
        allowTargetChatTrigger,
        authorizedSendersJson,
        now,
        userId
      );

    const sentences = parseScriptSentences(scriptText);
    const rt = this.getRuntimeRow(userId);
    const clampedIndex = Math.min(rt.current_index, sentences.length);
    this.db
      .prepare(
        `UPDATE automation_runtime
         SET total_messages = ?, current_index = ?, updated_at = ?
         WHERE user_id = ?`
      )
      .run(sentences.length, clampedIndex, now, userId);

    // Hot-reload delay immediately without restarting active runner
    const runner = this.runners.get(userId);
    if (runner && patch.delayMs !== undefined) {
      runner.wakeUp();
    }

    const state = this.getFullState(userId);
    this.emitState(userId);
    return state;
  }

  start(userId) {
    this.ensureUserRows(userId);
    const cfg = this.getConfigRow(userId);
    const rt = this.getRuntimeRow(userId);
    const sentences = parseScriptSentences(cfg.script_text);

    if (!cfg.target_jid) {
      throw new Error('Target chat or recipient number is required before starting.');
    }
    if (sentences.length === 0) {
      throw new Error('Message script is empty. Add at least one sentence.');
    }
    if (!this.isConnectedFn(userId)) {
      throw new Error('WhatsApp is not connected. Connect your account first.');
    }

    let nextIndex = rt.current_index;
    let messagesSent = rt.messages_sent;
    if (rt.status === 'completed' || rt.status === 'stopped' || nextIndex >= sentences.length) {
      nextIndex = 0;
      messagesSent = 0;
    }

    this.db
      .prepare(
        `UPDATE automation_runtime
         SET status = 'running',
             current_index = ?,
             messages_sent = ?,
             total_messages = ?,
             last_error = '',
             updated_at = ?
         WHERE user_id = ?`
      )
      .run(nextIndex, messagesSent, sentences.length, Date.now(), userId);

    this.startLoopIfNeeded(userId);
    const state = this.getFullState(userId);
    this.emitState(userId);
    return state;
  }

  pause(userId, reason = '') {
    this.ensureUserRows(userId);
    const rt = this.getRuntimeRow(userId);
    if (rt.status !== 'running' && rt.status !== 'interrupted') {
      return this.getFullState(userId);
    }

    const nextStatus = reason === 'connection_lost' ? 'interrupted' : 'paused';
    this.stopRunner(userId);
    this.db
      .prepare(
        `UPDATE automation_runtime
         SET status = ?, last_error = ?, updated_at = ?
         WHERE user_id = ?`
      )
      .run(nextStatus, reason === 'connection_lost' ? 'Connection interrupted — position saved' : '', Date.now(), userId);

    const state = this.getFullState(userId);
    this.emitState(userId);
    return state;
  }

  stop(userId) {
    this.ensureUserRows(userId);
    this.stopRunner(userId);
    const cfg = this.getConfigRow(userId);
    const sentences = parseScriptSentences(cfg.script_text);
    this.db
      .prepare(
        `UPDATE automation_runtime
         SET status = 'stopped',
             current_index = 0,
             messages_sent = 0,
             total_messages = ?,
             last_sent_hash = '',
             last_error = '',
             updated_at = ?
         WHERE user_id = ?`
      )
      .run(sentences.length, Date.now(), userId);

    const state = this.getFullState(userId);
    this.emitState(userId);
    return state;
  }

  handleConnectionLost(userId) {
    const rt = this.getRuntimeRow(userId);
    if (rt.status === 'running') {
      this.pause(userId, 'connection_lost');
    }
  }

  /**
   * Processes an incoming WhatsApp message silently.
   * Returns true if the message matched an authorized secret control keyword.
   */
  handleIncomingMessage(userId, { text, remoteJid, participant, fromMe }) {
    if (!text) return false;
    const cfg = this.getConfigRow(userId);
    if (!cfg.has_keyword) return false;

    const authorizedSenders = JSON.parse(cfg.authorized_senders_json || '[]');
    const senderJid = normalizeTargetJid(participant || remoteJid || '');
    const normalizedRemote = normalizeTargetJid(remoteJid || '');
    const normalizedTarget = normalizeTargetJid(cfg.target_jid || '');

    const isAuthorized =
      (Boolean(cfg.allow_self_trigger) && Boolean(fromMe)) ||
      (Boolean(cfg.allow_target_chat_trigger) &&
        normalizedTarget &&
        normalizedRemote === normalizedTarget) ||
      (senderJid && authorizedSenders.includes(senderJid));

    if (!isAuthorized) {
      return false;
    }

    const matched = verifyControlKeyword(text, cfg);
    if (!matched) {
      return false;
    }

    const rt = this.getRuntimeRow(userId);
    if (rt.status === 'running') {
      this.logger.info({ userId }, 'Silent control keyword matched: pausing automation');
      this.pause(userId);
    } else {
      try {
        this.logger.info({ userId }, 'Silent control keyword matched: starting/resuming automation');
        this.start(userId);
      } catch (err) {
        this.logger.warn({ userId, err: err.message }, 'Silent keyword start ignored');
      }
    }
    return true;
  }

  stopRunner(userId) {
    const runner = this.runners.get(userId);
    if (runner) {
      runner.cancelled = true;
      runner.wakeUp();
      this.runners.delete(userId);
    }
  }

  startLoopIfNeeded(userId) {
    if (this.runners.has(userId)) {
      return;
    }

    const runToken = crypto.randomUUID();
    const runner = {
      token: runToken,
      cancelled: false,
      sleepTimer: null,
      sleepResolve: null,
      wakeUp() {
        if (this.sleepTimer) {
          clearTimeout(this.sleepTimer);
          this.sleepTimer = null;
        }
        if (this.sleepResolve) {
          const resolve = this.sleepResolve;
          this.sleepResolve = null;
          resolve();
        }
      },
    };
    this.runners.set(userId, runner);

    this.runLoop(userId, runner).catch((err) => {
      this.logger.error({ userId, err: err.message }, 'Automation loop crashed');
      if (this.runners.get(userId) === runner) {
        this.runners.delete(userId);
      }
    });
  }

  async waitWithHotReload(userId, runner, startTimeMs) {
    while (!runner.cancelled) {
      const cfg = this.getConfigRow(userId);
      const targetDelay = Math.max(0, Number(cfg.delay_ms) || 0);
      const elapsed = Date.now() - startTimeMs;
      const remaining = targetDelay - elapsed;
      if (remaining <= 0) {
        return;
      }

      await new Promise((resolve) => {
        runner.sleepResolve = resolve;
        runner.sleepTimer = setTimeout(() => {
          runner.sleepTimer = null;
          runner.sleepResolve = null;
          resolve();
        }, remaining);
      });
    }
  }

  async runLoop(userId, runner) {
    try {
      while (!runner.cancelled) {
        const cfg = this.getConfigRow(userId);
        const rt = this.getRuntimeRow(userId);
        if (rt.status !== 'running') {
          break;
        }

        const sentences = parseScriptSentences(cfg.script_text);
        if (rt.current_index >= sentences.length) {
          this.db
            .prepare(
              `UPDATE automation_runtime
               SET status = 'completed', total_messages = ?, updated_at = ?
               WHERE user_id = ?`
            )
            .run(sentences.length, Date.now(), userId);
          this.emitState(userId);
          break;
        }

        if (!this.isConnectedFn(userId)) {
          this.pause(userId, 'connection_lost');
          break;
        }

        const index = rt.current_index;
        const outgoingText = applySuffix(sentences[index], cfg.suffix);
        const dedupHash = crypto
          .createHash('sha256')
          .update(`${runner.token}:${index}:${cfg.target_jid}:${outgoingText}`)
          .digest('hex');

        if (rt.last_sent_hash === dedupHash) {
          // Guard against accidental duplicate dispatch on the same index
          this.db
            .prepare(
              `UPDATE automation_runtime
               SET current_index = ?, updated_at = ?
               WHERE user_id = ?`
            )
            .run(index + 1, Date.now(), userId);
          continue;
        }

        try {
          await this.sendMessageFn(userId, cfg.target_jid, outgoingText);
        } catch (err) {
          this.logger.warn({ userId, err: err.message }, 'Send failed during automation');
          this.db
            .prepare(
              `UPDATE automation_runtime
               SET status = 'interrupted', last_error = ?, updated_at = ?
               WHERE user_id = ?`
            )
            .run(err.message || 'Send failed', Date.now(), userId);
          this.emitState(userId);
          break;
        }

        if (runner.cancelled) {
          break;
        }

        const sentAt = Date.now();
        this.db.transaction(() => {
          this.db
            .prepare(
              `UPDATE automation_runtime
               SET current_index = ?,
                   messages_sent = messages_sent + 1,
                   total_messages = ?,
                   last_sent_hash = ?,
                   last_error = '',
                   updated_at = ?
               WHERE user_id = ?`
            )
            .run(index + 1, sentences.length, dedupHash, sentAt, userId);

          this.db
            .prepare(
              `INSERT INTO message_logs (user_id, target_jid, message_index, content_hash, status, created_at)
               VALUES (?, ?, ?, ?, 'sent', ?)`
            )
            .run(userId, cfg.target_jid, index, dedupHash, sentAt);
        })();

        this.emitState(userId);

        if (index + 1 >= sentences.length) {
          this.db
            .prepare(
              `UPDATE automation_runtime
               SET status = 'completed', total_messages = ?, updated_at = ?
               WHERE user_id = ?`
            )
            .run(sentences.length, Date.now(), userId);
          this.emitState(userId);
          break;
        }

        await this.waitWithHotReload(userId, runner, sentAt);
      }
    } finally {
      if (this.runners.get(userId) === runner) {
        this.runners.delete(userId);
      }
    }
  }
}
