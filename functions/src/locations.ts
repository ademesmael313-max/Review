import {HttpsError} from 'firebase-functions/v2/https';
import {getValidAccessToken} from './connections';
import type {AccountDeps} from './accountDeps';
import type {LocationRecord} from './accountTypes';

export function locationIdFromName(locationName: string): string {
  const segments = locationName.split('/').filter(Boolean);
  return segments[segments.length - 1] ?? locationName;
}

export async function listGoogleLocations(deps: AccountDeps, uid: string): Promise<LocationRecord[]> {
  const accessToken = await getValidAccessToken(deps, uid);
  const client = deps.createClient(accessToken);

  const accounts = await client.listAccounts();
  if (accounts.items.length === 0) {
    throw new HttpsError('failed-precondition', 'No Google Business Profile accounts were found for this Google account.');
  }

  const existing = await deps.store.listLocations(uid);
  const selectedIds = new Set(existing.filter((location) => location.selected).map((location) => location.id));
  const saved: LocationRecord[] = [];

  for (const account of accounts.items) {
    let pageToken: string | null = null;
    let pages = 0;
    do {
      const page = await client.listLocations(account.name, pageToken ?? undefined);
      for (const location of page.items) {
        const id = locationIdFromName(location.name);
        const record: LocationRecord = {
          id,
          locationName: location.name,
          title: location.title,
          address: location.address,
          hasGoogleReview: location.metadata?.hasGoogleReview ?? true,
          // Keep the owner's previous selection; first sync selects nothing until they choose.
          selected: selectedIds.has(id),
        };
        await deps.store.saveLocation(uid, record);
        saved.push(record);
      }
      pageToken = page.nextPageToken;
      pages += 1;
    } while (pageToken && pages < 20);
  }

  return saved;
}

export async function setSelectedLocations(
  deps: AccountDeps,
  uid: string,
  locationIds: string[],
): Promise<LocationRecord[]> {
  const unique = [...new Set(locationIds.map((id) => id.trim()).filter(Boolean))];
  const known = await deps.store.listLocations(uid);
  const knownIds = new Set(known.map((location) => location.id));
  const unknown = unique.filter((id) => !knownIds.has(id));
  if (unknown.length > 0) {
    throw new HttpsError('invalid-argument', `Unknown location: ${unknown[0]}`);
  }
  if (unique.length > 20) {
    throw new HttpsError('invalid-argument', 'Select at most 20 locations.');
  }
  await deps.store.setSelectedLocations(uid, unique);
  return known.map((location) => ({...location, selected: unique.includes(location.id)}));
}

export async function selectedLocations(deps: AccountDeps, uid: string): Promise<LocationRecord[]> {
  const locations = await deps.store.listLocations(uid);
  return locations.filter((location) => location.selected);
}
