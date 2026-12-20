import { request } from '../api/http';

const CANVAS_WIDTH = 240;
const CANVAS_HEIGHT = 60;
const CANVAS_TEXT = 'account-guard \u{1F512} 0123456789';

async function sha256Hex(value: string): Promise<string> {
  const digest = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(value));
  return Array.from(new Uint8Array(digest), (byte) => byte.toString(16).padStart(2, '0')).join('');
}

/** Rendering differs slightly between GPUs, drivers and fonts; only its hash leaves the browser. */
async function canvasSignal(): Promise<string | undefined> {
  const canvas = document.createElement('canvas');
  canvas.width = CANVAS_WIDTH;
  canvas.height = CANVAS_HEIGHT;
  const context = canvas.getContext('2d');
  if (!context) return undefined;
  context.textBaseline = 'top';
  context.font = '16px sans-serif';
  context.fillStyle = '#2f5d8a';
  context.fillRect(4, 4, 80, 24);
  context.fillStyle = '#b54708';
  context.fillText(CANVAS_TEXT, 8, 32);
  return sha256Hex(canvas.toDataURL());
}

async function collectSignals(): Promise<Record<string, string>> {
  const signals: Record<string, string | undefined> = {
    userAgent: navigator.userAgent,
    language: navigator.language,
    timezone: Intl.DateTimeFormat().resolvedOptions().timeZone,
    screen: `${screen.width}x${screen.height}x${screen.colorDepth}`,
    platform: navigator.platform,
    hardwareConcurrency: String(navigator.hardwareConcurrency ?? ''),
    canvas: await canvasSignal().catch(() => undefined),
  };
  return Object.fromEntries(Object.entries(signals).filter((entry): entry is [string, string] => Boolean(entry[1])));
}

/**
 * Lets the server recognise this browser. The server answers with a cookie that scripts
 * cannot read; nothing is stored in the page. Failures are ignored: sign-in still works.
 */
export async function identifyDevice(): Promise<void> {
  try {
    await request<void>('/bff/device', { method: 'POST', body: JSON.stringify({ signals: await collectSignals() }) });
  } catch {
    // device recognition is best effort
  }
}
