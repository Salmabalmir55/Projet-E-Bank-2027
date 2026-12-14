import {inject} from '@angular/core';
import {CanActivateFn, Router} from '@angular/router';
import {AuthService} from './auth';

/** Garde de route: connecte + role requis (route.data['role']). Les droits reels restent verifies par l'API. */
export const roleGuard: CanActivateFn = (route) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  if (!auth.authenticated()) {
    auth.login();
    return false;
  }
  const role = route.data['role'] as string | undefined;
  if (role && !auth.roles().includes(role)) {
    return router.createUrlTree(['/forbidden']);
  }
  return true;
};
