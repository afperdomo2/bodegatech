import {
  parseBooleanParam,
  parsePage,
  parseSortDirection,
  parseSortField,
  parseStatus,
  statusToIsActive,
} from './query-params.utils';

describe('query-params.utils', () => {
  describe('parsePage', () => {
    it('parses a valid page', () => {
      expect(parsePage('3')).toBe(3);
    });

    it('falls back to the first page for missing or invalid values', () => {
      expect(parsePage(null)).toBe(1);
      expect(parsePage('0')).toBe(1);
      expect(parsePage('-2')).toBe(1);
      expect(parsePage('abc')).toBe(1);
      expect(parsePage('1.5')).toBe(1);
    });
  });

  describe('parseStatus', () => {
    it('keeps known statuses', () => {
      expect(parseStatus('active')).toBe('active');
      expect(parseStatus('inactive')).toBe('inactive');
    });

    it('normalizes missing or unknown statuses to all', () => {
      expect(parseStatus(null)).toBe('all');
      expect(parseStatus('archived')).toBe('all');
    });
  });

  describe('statusToIsActive', () => {
    it('maps UI statuses to the API boolean', () => {
      expect(statusToIsActive('active')).toBe(true);
      expect(statusToIsActive('inactive')).toBe(false);
      expect(statusToIsActive('all')).toBeNull();
    });
  });

  describe('parseSortField', () => {
    const allowed = ['createdAt', 'name'] as const;

    it('keeps allowed fields', () => {
      expect(parseSortField('name', allowed, 'createdAt')).toBe('name');
      expect(parseSortField('createdAt', allowed, 'createdAt')).toBe('createdAt');
    });

    it('falls back for unknown fields', () => {
      expect(parseSortField(null, allowed, 'createdAt')).toBe('createdAt');
      expect(parseSortField('description', allowed, 'createdAt')).toBe('createdAt');
    });
  });

  describe('parseSortDirection', () => {
    it('only accepts asc and defaults to desc', () => {
      expect(parseSortDirection('asc')).toBe('asc');
      expect(parseSortDirection('desc')).toBe('desc');
      expect(parseSortDirection(null)).toBe('desc');
      expect(parseSortDirection('ascending')).toBe('desc');
    });
  });

  describe('parseBooleanParam', () => {
    it('only true and 1 are truthy', () => {
      expect(parseBooleanParam('true')).toBe(true);
      expect(parseBooleanParam('1')).toBe(true);
      expect(parseBooleanParam('false')).toBe(false);
      expect(parseBooleanParam(null)).toBe(false);
      expect(parseBooleanParam('yes')).toBe(false);
    });
  });
});
