import test from 'node:test';
import assert from 'node:assert/strict';
import {
  isValidUid,
  maskUid,
  parseArgs,
  planGrantUpdate,
  planRevokeUpdate,
} from './grant-owner-entitlement.mjs';

test('parseArgs and isValidUid validate target UID strictly', () => {
  const parsed = parseArgs(['--uid', '  user_1234567890  ']);
  assert.equal(parsed.uid, 'user_1234567890');
  assert.equal(parsed.revoke, false);
  assert.equal(isValidUid(parsed.uid), true);

  assert.equal(isValidUid(''), false);
  assert.equal(isValidUid(null), false);
  assert.equal(isValidUid('bad/uid'), false);
  assert.equal(isValidUid('bad uid'), false);
  assert.equal(isValidUid('x'.repeat(129)), false);
});

test('maskUid redacts middle characters without exposing full UID', () => {
  const uid = 'av4AIkkRd4YBAOqsVfbIdIMa1yD2';
  const masked = maskUid(uid);
  assert.equal(masked, 'av4A...1yD2');
  assert.ok(!masked.includes(uid));
  assert.equal(maskUid('short'), 'sh***');
  assert.equal(maskUid('bad/id'), '[invalid]');
});

test('planGrantUpdate is idempotent and preserves existing grantedAtMs & unrelated claims', () => {
  const first = planGrantUpdate({ unrelatedClaim: 42 }, null, 1_700_000_000_000);
  assert.equal(first.claimsNeedUpdate, true);
  assert.equal(first.docNeedsUpdate, true);
  assert.deepEqual(first.nextClaims, {
    unrelatedClaim: 42,
    fullUnlock: true,
    entitlement: 'full_unlock',
  });
  assert.deepEqual(first.nextDoc, {
    active: true,
    tier: 'full_unlock',
    grantedAtMs: 1_700_000_000_000,
  });

  // Duplicate execution on already-active state performs zero updates and keeps original grantedAtMs
  const second = planGrantUpdate(first.nextClaims, first.nextDoc, 1_800_000_000_000);
  assert.equal(second.claimsNeedUpdate, false);
  assert.equal(second.docNeedsUpdate, false);
  assert.equal(second.nextDoc.grantedAtMs, 1_700_000_000_000);
});

test('planRevokeUpdate strips fullUnlock, entitlement, and role=owner idempotently', () => {
  const initialClaims = {
    fullUnlock: true,
    entitlement: 'full_unlock',
    role: 'owner',
    unrelated: 'keep',
  };
  const initialDoc = { active: true, tier: 'full_unlock', grantedAtMs: 1_700_000_000_000 };

  const first = planRevokeUpdate(initialClaims, initialDoc, 1_700_000_500_000);
  assert.equal(first.claimsNeedUpdate, true);
  assert.equal(first.docNeedsUpdate, true);
  assert.deepEqual(first.nextClaims, { unrelated: 'keep' });
  assert.deepEqual(first.nextDoc, {
    active: false,
    tier: 'standard',
    updatedAtMs: 1_700_000_500_000,
  });

  // Non-owner roles remain intact
  const nonOwner = planRevokeUpdate({ role: 'beta_tester', fullUnlock: true }, initialDoc, 1_700_000_500_000);
  assert.equal(nonOwner.nextClaims.role, 'beta_tester');

  // Repeat revoke is a clean no-op
  const second = planRevokeUpdate(first.nextClaims, first.nextDoc, 1_800_000_000_000);
  assert.equal(second.claimsNeedUpdate, false);
  assert.equal(second.docNeedsUpdate, false);
  assert.equal(second.nextDoc.updatedAtMs, 1_700_000_500_000);
});
