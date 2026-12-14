import {Injectable, PLATFORM_ID, inject, signal, computed} from '@angular/core';
import {isPlatformBrowser} from '@angular/common';
import Keycloak from 'keycloak-js';

export const KEYCLOAK_URL = 'http://localhost:8180';
export const KEYCLOAK_REALM = 'ebank';
export const KEYCLOAK_CLIENT = 'ebank-front';

/** Authentification OIDC (Keycloak, flux code + PKCE). Inactive cote serveur (SSR). */
@Injectable({providedIn: 'root'})
export class AuthService {
  private readonly browser = isPlatformBrowser(inject(PLATFORM_ID));
  private keycloak?: Keycloak;

  readonly authenticated = signal(false);
  readonly username = signal<string | undefined>(undefined);
  readonly roles = signal<string[]>([]);
  readonly isClient = computed(() => this.roles().includes('CLIENT'));
  readonly isAdvisor = computed(() => this.roles().includes('ADVISOR'));

  /** Appele au demarrage: restaure la session Keycloak si elle existe. */
  async init(): Promise<void> {
    if (!this.browser) return;
    this.keycloak = new Keycloak({url: KEYCLOAK_URL, realm: KEYCLOAK_REALM, clientId: KEYCLOAK_CLIENT});
    try {
      await this.keycloak.init({onLoad: 'check-sso', pkceMethod: 'S256', checkLoginIframe: false});
    } catch (e) {
      console.error('Keycloak indisponible', e);
      return;
    }
    this.sync();
    this.keycloak.onAuthSuccess = () => this.sync();
    this.keycloak.onAuthLogout = () => this.sync();
  }

  private sync(): void {
    const kc = this.keycloak!;
    this.authenticated.set(!!kc.authenticated);
    this.username.set(kc.tokenParsed?.['preferred_username']);
    this.roles.set(kc.tokenParsed?.['realm_access']?.['roles'] ?? []);
  }

  login(): Promise<void> | undefined {
    return this.keycloak?.login({redirectUri: window.location.href});
  }

  logout(): Promise<void> | undefined {
    return this.keycloak?.logout({redirectUri: window.location.origin});
  }

  /** Jeton valide (renouvele s'il expire dans moins de 30 s), ou undefined. */
  async token(): Promise<string | undefined> {
    if (!this.keycloak?.authenticated) return undefined;
    try {
      await this.keycloak.updateToken(30);
    } catch {
      this.sync();
      return undefined;
    }
    return this.keycloak.token;
  }
}
