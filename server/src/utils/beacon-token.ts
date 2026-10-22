import { createHmac, randomBytes, randomInt, timingSafeEqual } from 'crypto';

// Must match android/app/src/main/java/com/kdvc/mobile/ble/BleProtocol.kt
export const SLOT_SECONDS = 30;
export const TOKEN_BYTES = 6;
export const SECRET_BYTES = 16;
// Accept tokens from a little in the past (BLE/scan latency) and one slot ahead (clock skew).
const SLOTS_BEHIND = 2;
const SLOTS_AHEAD = 1;

export function slotAt(nowMs: number): number {
  return Math.floor(nowMs / 1000 / SLOT_SECONDS);
}

export function tokenFor(secret: Uint8Array, slot: number): Buffer {
  const message = Buffer.alloc(8);
  message.writeBigInt64BE(BigInt(slot));
  return createHmac('sha256', secret)
    .update(message)
    .digest()
    .subarray(0, TOKEN_BYTES);
}

/** Six-digit fallback code shown on the teacher's screen. */
export function codeFor(token: Buffer): string {
  return (token.readUInt32BE(0) % 1_000_000).toString().padStart(6, '0');
}

function candidateSlots(nowMs: number): number[] {
  const current = slotAt(nowMs);
  const slots: number[] = [];
  for (let s = current - SLOTS_BEHIND; s <= current + SLOTS_AHEAD; s++) {
    slots.push(s);
  }
  return slots;
}

export function isValidToken(
  secret: Uint8Array,
  tokenHex: string,
  nowMs = Date.now(),
): boolean {
  if (!/^[0-9a-f]{12}$/i.test(tokenHex)) return false;
  const given = Buffer.from(tokenHex, 'hex');
  return candidateSlots(nowMs).some((slot) =>
    timingSafeEqual(tokenFor(secret, slot), given),
  );
}

export function isValidCode(
  secret: Uint8Array,
  code: string,
  nowMs = Date.now(),
): boolean {
  if (!/^\d{6}$/.test(code)) return false;
  return candidateSlots(nowMs).some(
    (slot) => codeFor(tokenFor(secret, slot)) === code,
  );
}

export function newBeaconSecret(): Uint8Array<ArrayBuffer> {
  return new Uint8Array(randomBytes(SECRET_BYTES));
}

/** Positive signed int32, so it round-trips through Kotlin's Int. */
export function newBeaconId(): number {
  return randomInt(1, 2 ** 31 - 1);
}
