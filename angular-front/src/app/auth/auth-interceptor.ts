import {HttpInterceptorFn} from '@angular/common/http';
import {inject} from '@angular/core';
import {from, switchMap} from 'rxjs';
import {AuthService} from './auth';

/** Ajoute le jeton Bearer aux appels vers les API de credits et de notifications. */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.includes('/CREDIT-SERVICE/') && !req.url.includes('/NOTIFICATION-SERVICE/')) return next(req);
  const auth = inject(AuthService);
  return from(auth.token()).pipe(
    switchMap(token => next(token ? req.clone({setHeaders: {Authorization: `Bearer ${token}`}}) : req))
  );
};
