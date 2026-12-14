import { ApplicationConfig, provideAppInitializer, provideBrowserGlobalErrorListeners, inject } from '@angular/core';
import { provideRouter } from '@angular/router';

import { routes } from './app.routes';
import {provideHttpClient, withFetch, withInterceptors} from '@angular/common/http';
import {provideMarkdown} from 'ngx-markdown';
import {loadingInterceptorInterceptor} from './interceptors/loading-interceptor';
import {authInterceptor} from './auth/auth-interceptor';
import {AuthService} from './auth/auth';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),
    provideMarkdown(),
    provideHttpClient(withFetch(), withInterceptors([authInterceptor, loadingInterceptorInterceptor])),
    provideAppInitializer(() => inject(AuthService).init())
  ]
};
