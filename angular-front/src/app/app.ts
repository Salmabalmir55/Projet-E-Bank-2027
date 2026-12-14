import { Component, inject, signal } from '@angular/core';
import {RouterLink, RouterOutlet} from '@angular/router';
import {AuthService} from './auth/auth';
import {NotificationService} from './notifications/notification.service';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink],
  templateUrl: './app.html',
  styleUrl: './app.css'
})
export class App {
  protected readonly title = signal('angular-front');
  protected readonly auth = inject(AuthService);
  protected readonly notifications = inject(NotificationService);
}
