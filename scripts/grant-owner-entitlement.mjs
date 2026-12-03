#!/usr/bin/env node
/**
 * Admin helper to grant or revoke Lucy's server-authoritative Full Unlock entitlement
 * for a specific Firebase Authentication UID.
 *
 * Security model:
 * - No email addresses, UIDs, or service account keys are stored in this repository.
 * - Requires GOOGLE_APPLICATION_CREDENTIALS pointing to a Firebase Admin service account JSON
 *   (or running inside an authenticated Google Cloud shell / workload identity).
 * - Idempotent: repeated runs preserve existing grantedAtMs and avoid redundant writes.
 * - Privacy-safe logging: never prints full UIDs, emails, or credential details.
 *
 * Usage:
 *   npm install --no-save firebase-admin  (run externally, outside the Android repo if preferred)
 *   node scripts/grant-owner-entitlement.mjs --uid <FIREBASE_UID>
 *   node scripts/grant-owner-entitlement.mjs --uid <FIREBASE_UID> --revoke
 */

import path from 'node:path';
import process from 'node:process';
import { pathToFileURL } from 'node:url';

export function parseArgs(argv) {
  const args = { uid: null, revoke: false };
  for (let i = 0; i < argv.length; i++) {
    const token = argv[i];
    if (token === '--uid' && argv[i + 1]) {
      args.uid = argv[i + 1].trim();
      i++;
    } else if (token === '--revoke') {
      args.revoke = true;
    }
  }
  return args;
}

export function isValidUid(uid) {
  return (
    typeof uid === 'string' &&
    uid.length > 0 &&
    uid.length <= 128 &&
    !uid.includes('/') &&
    !/\s/.test(uid)
  );
}

export function maskUid(uid) {
  if (!isValidUid(uid)) return '[invalid]';
  if (uid.length <= 8) {
    return `${uid.slice(0, 2)}***`;
  }
  return `${uid.slice(0, 4)}...${uid.slice(-4)}`;
}

export function planGrantUpdate(existingClaims = {}, existingDoc = null, nowMs = Date.now()) {
  const claimsNeedUpdate =
    existingClaims.fullUnlock !== true || existingClaims.entitlement !== 'full_unlock';
  const nextClaims = {
    ...existingClaims,
    fullUnlock: true,
    entitlement: 'full_unlock',
  };

  const docAlreadyActive =
    existingDoc !== null &&
    existingDoc !== undefined &&
    existingDoc.active === true &&
    existingDoc.tier === 'full_unlock';

  const nextDoc = {
    active: true,
    tier: 'full_unlock',
    grantedAtMs:
      typeof existingDoc?.grantedAtMs === 'number' && existingDoc.grantedAtMs > 0
        ? existingDoc.grantedAtMs
        : nowMs,
  };

  return {
    claimsNeedUpdate,
    docNeedsUpdate: !docAlreadyActive,
    nextClaims,
    nextDoc,
  };
}

export function planRevokeUpdate(existingClaims = {}, existingDoc = null, nowMs = Date.now()) {
  const nextClaims = { ...existingClaims };
  let claimsNeedUpdate = false;
  if ('fullUnlock' in nextClaims) {
    delete nextClaims.fullUnlock;
    claimsNeedUpdate = true;
  }
  if ('entitlement' in nextClaims) {
    delete nextClaims.entitlement;
    claimsNeedUpdate = true;
  }
  if (nextClaims.role === 'owner') {
    delete nextClaims.role;
    claimsNeedUpdate = true;
  }

  const docAlreadyStandard =
    existingDoc !== null &&
    existingDoc !== undefined &&
    existingDoc.active === false &&
    existingDoc.tier === 'standard';

  const docNeedsUpdate = existingDoc !== null && existingDoc !== undefined ? !docAlreadyStandard : true;

  const nextDoc = {
    active: false,
    tier: 'standard',
    updatedAtMs:
      docAlreadyStandard && typeof existingDoc?.updatedAtMs === 'number'
        ? existingDoc.updatedAtMs
        : nowMs,
  };

  return {
    claimsNeedUpdate,
    docNeedsUpdate,
    nextClaims,
    nextDoc,
  };
}

async function runCli() {
  const { uid, revoke } = parseArgs(process.argv.slice(2));
  if (!isValidUid(uid)) {
    console.error('Usage: node scripts/grant-owner-entitlement.mjs --uid <FIREBASE_UID> [--revoke]');
    process.exit(1);
  }

  const projectId = process.env.FIREBASE_PROJECT_ID || 'lucy-4a8b8';
  const { initializeApp, applicationDefault } = await import('firebase-admin/app');
  const { getAuth } = await import('firebase-admin/auth');
  const { getFirestore } = await import('firebase-admin/firestore');

  initializeApp({
    credential: applicationDefault(),
    projectId,
  });

  const auth = getAuth();
  const db = getFirestore();

  const userRecord = await auth.getUser(uid);
  const existingClaims = userRecord.customClaims ?? {};
  const statusRef = db.collection('users').doc(uid).collection('entitlement').doc('status');
  const statusSnap = await statusRef.get();
  const existingDoc = statusSnap.exists ? statusSnap.data() : null;
  const masked = maskUid(uid);

  if (revoke) {
    const plan = planRevokeUpdate(existingClaims, existingDoc, Date.now());
    if (plan.claimsNeedUpdate) {
      await auth.setCustomUserClaims(uid, plan.nextClaims);
    }
    if (plan.docNeedsUpdate) {
      await statusRef.set(plan.nextDoc);
    }
    if (!plan.claimsNeedUpdate && !plan.docNeedsUpdate) {
      console.log(`Owner entitlement already revoked for uid=${masked} (no changes needed).`);
    } else {
      console.log(`Revoked fullUnlock entitlement for uid=${masked}.`);
    }
  } else {
    const plan = planGrantUpdate(existingClaims, existingDoc, Date.now());
    if (plan.claimsNeedUpdate) {
      await auth.setCustomUserClaims(uid, plan.nextClaims);
    }
    if (plan.docNeedsUpdate) {
      await statusRef.set(plan.nextDoc);
    }
    if (!plan.claimsNeedUpdate && !plan.docNeedsUpdate) {
      console.log(`Owner fullUnlock entitlement already active for uid=${masked} (idempotent no-op).`);
    } else {
      console.log(`Granted fullUnlock entitlement (claims + Firestore status) for uid=${masked}.`);
    }
  }
}

const isMain =
  Boolean(process.argv[1]) &&
  import.meta.url === pathToFileURL(path.resolve(process.argv[1])).href;

if (isMain) {
  await runCli();
}
