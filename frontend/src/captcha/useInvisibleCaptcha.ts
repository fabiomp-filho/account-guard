import { useCallback, useEffect, useRef } from 'react';

const TURNSTILE_SCRIPT_URL = 'https://challenges.cloudflare.com/turnstile/v0/api.js?render=explicit';
const TOKEN_WAIT_MS = 3000;
const TOKEN_POLL_MS = 100;

let scriptLoading: Promise<void> | undefined;

function loadTurnstile(): Promise<void> {
  scriptLoading ??= new Promise((resolve, reject) => {
    const script = document.createElement('script');
    script.src = TURNSTILE_SCRIPT_URL;
    script.async = true;
    script.onload = () => resolve();
    script.onerror = () => reject(new Error('CAPTCHA script could not be loaded'));
    document.head.appendChild(script);
  });
  return scriptLoading;
}

/**
 * Runs Cloudflare Turnstile on every sign-in form. It stays invisible unless Cloudflare
 * needs the person to interact. The token is always sent; the server decides whether
 * it has to be valid, so the page never shows whether the attempt was challenged.
 */
export function useInvisibleCaptcha(siteKey: string | undefined) {
  const containerRef = useRef<HTMLDivElement>(null);
  const widgetIdRef = useRef<string>(undefined);

  useEffect(() => {
    if (!siteKey) return;
    let cancelled = false;
    loadTurnstile()
      .then(() => {
        if (cancelled || !containerRef.current || !window.turnstile) return;
        widgetIdRef.current = window.turnstile.render(containerRef.current, {
          sitekey: siteKey,
          appearance: 'interaction-only',
          size: 'flexible',
          'refresh-expired': 'auto',
        });
      })
      .catch(() => {
        // Without the widget the server may refuse challenged attempts; nothing else breaks.
      });
    return () => {
      cancelled = true;
      if (widgetIdRef.current && window.turnstile) {
        window.turnstile.remove(widgetIdRef.current);
        widgetIdRef.current = undefined;
      }
    };
  }, [siteKey]);

  /** Waits briefly for the background check to finish, so a fast submit still carries a token. */
  const takeToken = useCallback(async (): Promise<string | undefined> => {
    const deadline = Date.now() + TOKEN_WAIT_MS;
    while (Date.now() < deadline) {
      const widgetId = widgetIdRef.current;
      const token = widgetId && window.turnstile?.getResponse(widgetId);
      if (token) return token;
      await new Promise((resolve) => setTimeout(resolve, TOKEN_POLL_MS));
    }
    return undefined;
  }, []);

  /** Tokens are single-use: get a fresh one after every attempt. */
  const reset = useCallback(() => {
    if (widgetIdRef.current && window.turnstile) {
      window.turnstile.reset(widgetIdRef.current);
    }
  }, []);

  return { containerRef, takeToken, reset };
}
