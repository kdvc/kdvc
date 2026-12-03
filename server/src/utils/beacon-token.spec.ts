import {
  SLOT_SECONDS,
  codeFor,
  isValidCode,
  isValidToken,
  newBeaconId,
  slotAt,
  tokenFor,
} from './beacon-token';

// Shared with android BleProtocolTest — keep both in sync.
const SECRET = Uint8Array.from({ length: 16 }, (_, i) => i);
const VECTOR_SLOT = 1000;
const VECTOR_TOKEN = '41a4f5563311';
const VECTOR_CODE = '329750';

const msAtSlot = (slot: number) => slot * SLOT_SECONDS * 1000 + 1;

describe('beacon-token', () => {
  it('matches the shared test vector', () => {
    const token = tokenFor(SECRET, VECTOR_SLOT);
    expect(token.toString('hex')).toBe(VECTOR_TOKEN);
    expect(codeFor(token)).toBe(VECTOR_CODE);
  });

  it('computes slots from wall-clock time', () => {
    expect(slotAt(msAtSlot(VECTOR_SLOT))).toBe(VECTOR_SLOT);
  });

  it('accepts the current, two previous and the next slot', () => {
    const now = msAtSlot(VECTOR_SLOT);
    for (const slot of [998, 999, 1000, 1001]) {
      const token = tokenFor(SECRET, slot);
      expect(isValidToken(SECRET, token.toString('hex'), now)).toBe(true);
      expect(isValidCode(SECRET, codeFor(token), now)).toBe(true);
    }
  });

  it('rejects expired, future and malformed tokens', () => {
    const now = msAtSlot(VECTOR_SLOT);
    expect(
      isValidToken(SECRET, tokenFor(SECRET, 997).toString('hex'), now),
    ).toBe(false);
    expect(
      isValidToken(SECRET, tokenFor(SECRET, 1002).toString('hex'), now),
    ).toBe(false);
    expect(isValidToken(SECRET, 'zz', now)).toBe(false);
    expect(isValidCode(SECRET, '12345', now)).toBe(false);
  });

  it('rejects tokens made with another secret', () => {
    const other = Uint8Array.from({ length: 16 }, () => 7);
    const token = tokenFor(other, VECTOR_SLOT).toString('hex');
    expect(isValidToken(SECRET, token, msAtSlot(VECTOR_SLOT))).toBe(false);
  });

  it('generates beacon ids that fit in a signed int32', () => {
    for (let i = 0; i < 100; i++) {
      const id = newBeaconId();
      expect(id).toBeGreaterThan(0);
      expect(id).toBeLessThan(2 ** 31);
    }
  });
});
