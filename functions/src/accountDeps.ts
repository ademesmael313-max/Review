import type {TokenCipher} from './crypto';
import type {GoogleBusinessClient} from './googleClient';
import type {AccountStore} from './accountTypes';

export interface GoogleConnectionConfig {
  clientId: string;
  clientSecret: string;
  redirectUri: string;
  scopes: string[];
  apiBaseUrl: string;
  tokenUrl: string;
}

export interface AccountDeps {
  store: AccountStore;
  cipher: TokenCipher;
  config: GoogleConnectionConfig;
  createClient: (accessToken: string) => GoogleBusinessClient;
  now?: () => number;
}

export const DEFAULT_SCOPES = [
  'https://www.googleapis.com/auth/business.manage',
];

export function googleConfigFromEnv(): GoogleConnectionConfig {
  return {
    clientId: process.env.GOOGLE_CLIENT_ID ?? '',
    clientSecret: process.env.GOOGLE_CLIENT_SECRET ?? '',
    redirectUri: process.env.GOOGLE_REDIRECT_URI ?? '',
    scopes: (process.env.GOOGLE_SCOPES ?? DEFAULT_SCOPES.join(' '))
      .split(/\s+/)
      .filter(Boolean),
    apiBaseUrl: process.env.GOOGLE_API_BASE_URL ?? 'https://businessprofile.googleapis.com',
    tokenUrl: process.env.GOOGLE_TOKEN_URL ?? 'https://oauth2.googleapis.com/token',
  };
}

export function nowMs(deps: AccountDeps): number {
  return deps.now ? deps.now() : Date.now();
}
