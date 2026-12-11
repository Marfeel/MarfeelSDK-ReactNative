import { describe, it, expect, beforeEach, vi } from 'vitest';
import { NativeModules } from 'react-native';
import { Newsletters, NewsletterError } from '../Newsletters';
import * as publicApi from '../index';
import type { Newsletter } from '../types';

const mockNativeModule = NativeModules.MarfeelSdk;

const daily: Newsletter = {
  id: 'daily',
  name: 'Daily',
  slug: 'daily',
  description: 'Every morning',
  image: 'https://example.com/daily.png',
  tags: ['news', 'morning'],
  schedule: { type: 'DAILY', timezoneId: 3, slots: [{ hour: 5, minute: 30 }] },
  timezone: 'Europe/Madrid',
  brand: 'Main',
  category: 'News',
  subscribersOnly: true,
  state: 'subscribed',
};

// The shape of a rejection of the native bridge: a code and a message.
const nativeError = (code: string, message: string) =>
  Object.assign(new Error(message), { code });

describe('Newsletters', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  describe('getNewsletters', () => {
    it('calls the bridge with no arguments and parses the list', async () => {
      mockNativeModule.newslettersGetNewsletters.mockResolvedValueOnce(
        JSON.stringify([daily])
      );

      const list = await Newsletters.getNewsletters();

      expect(mockNativeModule.newslettersGetNewsletters).toHaveBeenCalledWith();
      expect(list).toEqual([daily]);
    });

    it('keeps null fields and a false subscribersOnly', async () => {
      const bare = {
        ...daily,
        slug: null,
        schedule: null,
        subscribersOnly: false,
        state: null,
      };
      mockNativeModule.newslettersGetNewsletters.mockResolvedValueOnce(
        JSON.stringify([bare])
      );

      const [newsletter] = await Newsletters.getNewsletters();

      expect(newsletter).toMatchObject({
        slug: null,
        schedule: null,
        subscribersOnly: false,
        state: null,
      });
    });

    it('returns an empty list', async () => {
      expect(await Newsletters.getNewsletters()).toEqual([]);
    });

    it('rejects with a NewsletterError that has the status of the code', async () => {
      mockNativeModule.newslettersGetNewsletters.mockRejectedValueOnce(
        nativeError('NEWSLETTER_ERROR_403', 'contact lists are off')
      );

      const error = await Newsletters.getNewsletters().catch((e) => e);

      expect(error).toBeInstanceOf(NewsletterError);
      expect(error).toBeInstanceOf(Error);
      expect(error.name).toBe('NewsletterError');
      expect(error.status).toBe(403);
      expect(error.message).toBe('contact lists are off');
    });

    it('rejects with a null status for a timeout', async () => {
      mockNativeModule.newslettersGetNewsletters.mockRejectedValueOnce(
        nativeError('NEWSLETTER_ERROR', 'timeout')
      );

      const error = await Newsletters.getNewsletters().catch((e) => e);

      expect(error).toBeInstanceOf(NewsletterError);
      expect(error.status).toBeNull();
      expect(error.message).toBe('timeout');
    });

    it('does not change an error of another kind', async () => {
      const other = nativeError('E_SOMETHING', 'boom');
      mockNativeModule.newslettersGetNewsletters.mockRejectedValueOnce(other);

      const error = await Newsletters.getNewsletters().catch((e) => e);

      expect(error).toBe(other);
      expect(error).not.toBeInstanceOf(NewsletterError);
    });

    it('does not change an error whose code only starts like ours', async () => {
      const other = nativeError('NEWSLETTER_ERRORS_404', 'boom');
      mockNativeModule.newslettersGetNewsletters.mockRejectedValueOnce(other);

      expect(await Newsletters.getNewsletters().catch((e) => e)).toBe(other);
    });

    it('does not change an error with no code', async () => {
      const other = new Error('linking');
      mockNativeModule.newslettersGetNewsletters.mockRejectedValueOnce(other);

      expect(await Newsletters.getNewsletters().catch((e) => e)).toBe(other);
    });
  });

  describe('getSampleEdition', () => {
    it('sends the id and returns the HTML', async () => {
      mockNativeModule.newslettersGetSampleEdition.mockResolvedValueOnce(
        '<html><body>Hi</body></html>'
      );

      const html = await Newsletters.getSampleEdition('daily id');

      expect(mockNativeModule.newslettersGetSampleEdition).toHaveBeenCalledWith(
        'daily id'
      );
      expect(html).toBe('<html><body>Hi</body></html>');
    });

    it('rejects with status 404 when there is no sample', async () => {
      mockNativeModule.newslettersGetSampleEdition.mockRejectedValueOnce(
        nativeError('NEWSLETTER_ERROR_404', 'sample not found')
      );

      const error = await Newsletters.getSampleEdition('daily').catch((e) => e);

      expect(error).toBeInstanceOf(NewsletterError);
      expect(error.status).toBe(404);
      expect(error.message).toBe('sample not found');
    });
  });

  describe('subscribe', () => {
    it('sends ids, email and consents, and parses the results', async () => {
      mockNativeModule.newslettersSubscribe.mockResolvedValueOnce(
        JSON.stringify([
          { id: 'daily', status: 'accepted' },
          { id: 'ghost', status: 'not_found' },
        ])
      );

      const results = await Newsletters.subscribe(
        ['daily', 'ghost'],
        'reader@example.com',
        [{ id: 'newsletter-terms', versionId: 'placement-1' }]
      );

      expect(mockNativeModule.newslettersSubscribe).toHaveBeenCalledWith(
        ['daily', 'ghost'],
        'reader@example.com',
        [{ id: 'newsletter-terms', versionId: 'placement-1' }]
      );
      expect(results).toEqual([
        { id: 'daily', status: 'accepted' },
        { id: 'ghost', status: 'not_found' },
      ]);
    });

    it('sends a numeric versionId as a string', async () => {
      await Newsletters.subscribe(['daily'], 'reader@example.com', [
        { id: 'privacy-policy', versionId: 3 },
      ]);

      expect(mockNativeModule.newslettersSubscribe).toHaveBeenCalledWith(
        ['daily'],
        'reader@example.com',
        [{ id: 'privacy-policy', versionId: '3' }]
      );
    });

    it('leaves out a consent with no id or version', async () => {
      await Newsletters.subscribe(['daily'], 'reader@example.com', [
        { id: 'newsletter-terms', versionId: 'placement-1' },
        { id: 'no-version' } as never,
        { id: '', versionId: 'placement-2' },
      ]);

      expect(mockNativeModule.newslettersSubscribe).toHaveBeenCalledWith(
        ['daily'],
        'reader@example.com',
        [{ id: 'newsletter-terms', versionId: 'placement-1' }]
      );
    });

    it('sends an empty list without consents', async () => {
      await Newsletters.subscribe(['daily'], 'reader@example.com');

      expect(mockNativeModule.newslettersSubscribe).toHaveBeenCalledWith(
        ['daily'],
        'reader@example.com',
        []
      );
    });

    it('rejects with status 429 after too many attempts', async () => {
      mockNativeModule.newslettersSubscribe.mockRejectedValueOnce(
        nativeError('NEWSLETTER_ERROR_429', 'too many subscribe requests')
      );

      const error = await Newsletters.subscribe(['daily'], 'reader@example.com').catch(
        (e) => e
      );

      expect(error).toBeInstanceOf(NewsletterError);
      expect(error.status).toBe(429);
      expect(error.message).toBe('too many subscribe requests');
    });
  });

  it('is exported from the package entry', () => {
    expect(publicApi.Newsletters).toBe(Newsletters);
    expect(publicApi.NewsletterError).toBe(NewsletterError);
  });
});
