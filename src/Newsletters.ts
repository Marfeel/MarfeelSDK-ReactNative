import { NativeMarfeelSdk } from './NativeMarfeelSdk';
import type {
  Newsletter,
  NewsletterConsent,
  NewsletterSubscribeResult,
} from './types';

/**
 * The failure of a newsletter call.
 *
 * `status` is the HTTP status of the answer (400, 403, 404, 429, 503, ...). It is `null` when there
 * was no answer: the 3 second timeout (message `timeout`), a network error, an answer that cannot be
 * read, or an SDK that is not initialized. `message` is the error text of the server, or
 * `HTTP <status>` when the server gave none.
 */
export class NewsletterError extends Error {
  readonly status: number | null;

  constructor(status: number | null, message: string) {
    super(message);
    this.name = 'NewsletterError';
    this.status = status;
  }
}

// Both bridges reject a newsletter failure with this code, followed by `_<status>` when the server
// answered: NEWSLETTER_ERROR_404, or NEWSLETTER_ERROR for a timeout or a network error.
const ERROR_CODE = /^NEWSLETTER_ERROR(?:_(\d+))?$/;

function toNewsletterError(error: unknown): unknown {
  const { code, message } = (error ?? {}) as { code?: unknown; message?: unknown };
  const match = typeof code === 'string' ? ERROR_CODE.exec(code) : null;

  if (!match) return error;

  return new NewsletterError(
    match[1] ? Number(match[1]) : null,
    typeof message === 'string' ? message : ''
  );
}

const isSet = (value: unknown): value is string | number =>
  (typeof value === 'string' && value !== '') || typeof value === 'number';

async function call<T>(request: () => Promise<T>): Promise<T> {
  try {
    return await request();
  } catch (error) {
    throw toNewsletterError(error);
  }
}

/**
 * The newsletters of the site: list them, read a sample edition and subscribe the reader. It gives
 * the same answers as the web `newsletter` SDK and the native `Newsletters` modules (Android 1.20.0,
 * iOS 2.20.0).
 *
 * Each call has a limit of 3 seconds and rejects with a `NewsletterError` when it fails. Catch it and
 * keep the screen usable without the newsletter block.
 */
export const Newsletters = {
  /**
   * The newsletters that the site lists on its subscription page.
   *
   * Each one has a `state` only when the SDK already has the master id of the reader: it was
   * initialized with `enableCdp: true`, the reader did not refuse consent, and a resolve ended.
   * The call does not wait for it.
   */
  async getNewsletters(): Promise<Newsletter[]> {
    const json = await call(() => NativeMarfeelSdk.newslettersGetNewsletters());
    return JSON.parse(json) as Newsletter[];
  },

  /**
   * The HTML of the latest sent edition of a listed newsletter. Rejects with status 404 when the
   * newsletter is not listed or has no sent edition.
   */
  getSampleEdition(id: string): Promise<string> {
    return call(() => NativeMarfeelSdk.newslettersGetSampleEdition(id));
  },

  /**
   * Subscribes `email` to the newsletters, with the consents that the reader accepted (10 at most).
   *
   * The result has one answer for each newsletter. `accepted` does not confirm that the reader is
   * subscribed: call `getNewsletters` again. Rejects with status 429 after too many attempts.
   */
  async subscribe(
    newsletterIds: string[],
    email: string,
    consents: NewsletterConsent[] = []
  ): Promise<NewsletterSubscribeResult[]> {
    const json = await call(() =>
      NativeMarfeelSdk.newslettersSubscribe(
        // The bridges take strings only. A consent with no id or version is left out,
        // not sent with the text "undefined".
        newsletterIds.map(String),
        String(email),
        consents
          .filter(({ id, versionId }) => isSet(id) && isSet(versionId))
          .map(({ id, versionId }) => ({ id: String(id), versionId: String(versionId) }))
      )
    );
    return JSON.parse(json) as NewsletterSubscribeResult[];
  },
};
