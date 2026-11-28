import {
  formatDate,
  formatDateTime,
  formatFullDate,
  formatRelativeDate,
  formatRelativeDateTime,
} from './date.utils';

const normalize = (value: string) => value.replace(/[\u00a0\u202f]/g, ' ');

describe('date.utils', () => {
  beforeEach(() => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date('2026-06-15T12:00:00'));
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  describe('formatDate', () => {
    it('omits the year when the date belongs to the current year', () => {
      expect(formatDate('2026-11-27T15:04:00')).toBe('27 nov');
    });

    it('appends the two-digit year when the date belongs to another year', () => {
      expect(formatDate('2025-11-12T09:00:00')).toBe('12 nov 25');
      expect(formatDate('2024-04-23T14:30:00')).toBe('23 abr 24');
    });

    it('returns a dash for empty, null or invalid values', () => {
      expect(formatDate('')).toBe('—');
      expect(formatDate(null)).toBe('—');
      expect(formatDate(undefined)).toBe('—');
      expect(formatDate('not-a-date')).toBe('—');
    });
  });

  describe('formatDateTime', () => {
    it('keeps the 12-hour time and omits the year for the current year', () => {
      expect(normalize(formatDateTime('2026-11-27T15:04:00'))).toBe('27 nov, 3:04 p. m.');
    });

    it('appends the two-digit year for other years', () => {
      expect(normalize(formatDateTime('2024-04-23T14:30:00'))).toBe('23 abr 24, 2:30 p. m.');
    });

    it('returns a dash for empty or invalid values', () => {
      expect(formatDateTime('')).toBe('—');
      expect(formatDateTime('not-a-date')).toBe('—');
    });
  });

  describe('formatFullDate', () => {
    it('always includes the long month, the full year and the time', () => {
      expect(normalize(formatFullDate('2026-11-27T15:04:00'))).toBe(
        '27 de noviembre de 2026, 3:04 p. m.',
      );
      expect(normalize(formatFullDate('2024-04-23T14:30:00'))).toBe(
        '23 de abril de 2024, 2:30 p. m.',
      );
    });

    it('returns a dash for empty or invalid values', () => {
      expect(formatFullDate(null)).toBe('—');
      expect(formatFullDate('not-a-date')).toBe('—');
    });
  });

  describe('formatRelativeDate', () => {
    it('labels today, yesterday and tomorrow', () => {
      expect(formatRelativeDate('2026-06-15T08:05:00')).toBe('Hoy');
      expect(formatRelativeDate('2026-06-14T23:30:00')).toBe('Ayer');
      expect(formatRelativeDate('2026-06-16T00:10:00')).toBe('Mañana');
    });

    it('falls back to the short date for older dates', () => {
      expect(formatRelativeDate('2026-06-13T10:00:00')).toBe('13 jun');
      expect(formatRelativeDate('2025-11-12T09:00:00')).toBe('12 nov 25');
    });

    it('handles the year boundary', () => {
      vi.setSystemTime(new Date('2026-01-01T10:00:00'));
      expect(formatRelativeDate('2025-12-31T23:00:00')).toBe('Ayer');
      expect(formatRelativeDate('2025-12-31T10:00:00')).toBe('Ayer');
    });

    it('returns a dash for empty or invalid values', () => {
      expect(formatRelativeDate('')).toBe('—');
      expect(formatRelativeDate('not-a-date')).toBe('—');
    });
  });

  describe('formatRelativeDateTime', () => {
    it('keeps the time next to the relative label', () => {
      expect(normalize(formatRelativeDateTime('2026-06-15T08:05:00'))).toBe('Hoy, 8:05 a. m.');
      expect(normalize(formatRelativeDateTime('2026-06-14T23:30:00'))).toBe('Ayer, 11:30 p. m.');
      expect(normalize(formatRelativeDateTime('2026-06-16T09:00:00'))).toBe('Mañana, 9:00 a. m.');
    });

    it('falls back to the short date with time for older dates', () => {
      expect(normalize(formatRelativeDateTime('2025-11-12T09:00:00'))).toBe(
        '12 nov 25, 9:00 a. m.',
      );
    });

    it('returns a dash for empty or invalid values', () => {
      expect(formatRelativeDateTime('')).toBe('—');
      expect(formatRelativeDateTime('not-a-date')).toBe('—');
    });
  });
});
