import { describe, expect, it } from 'vitest';
import { addCodes, parseCodes } from './scanner';

describe('scanner', () => {
  it('splits and upper-cases codes typed by the scanner', () => {
    expect(parseCodes(' kdr10001, KDR10002\nkdr10003 ')).toEqual(['KDR10001', 'KDR10002', 'KDR10003']);
  });

  it('does not add the same copy twice (double scan)', () => {
    expect(addCodes(['KDR10001'], 'kdr10001 KDR10002')).toEqual(['KDR10001', 'KDR10002']);
  });

  it('ignores an empty scan', () => {
    expect(addCodes(['KDR10001'], '   ')).toEqual(['KDR10001']);
  });
});
