import { Routes } from '@angular/router';
import {Accounts} from './accounts/accounts';
import {BotUi} from './bot-ui/bot-ui';
import {CreditNew} from './credits/credit-new';
import {CreditMine} from './credits/credit-mine';
import {AdvisorRequests} from './advisor/advisor-requests';
import {AdvisorDashboard} from './advisor/advisor-dashboard';
import {Notifications} from './notifications/notifications';
import {TelegramLink} from './telegram/telegram-link';
import {Forbidden} from './forbidden';
import {roleGuard} from './auth/role-guard';

export const routes: Routes = [
  {path : "accounts", component : Accounts},
  {path : "bot", component : BotUi},
  {path : "credits/new", component : CreditNew, canActivate: [roleGuard], data: {role: 'CLIENT'}},
  {path : "credits/mine", component : CreditMine, canActivate: [roleGuard], data: {role: 'CLIENT'}},
  {path : "notifications", component : Notifications, canActivate: [roleGuard], data: {role: 'CLIENT'}},
  {path : "telegram", component : TelegramLink, canActivate: [roleGuard], data: {role: 'CLIENT'}},
  {path : "advisor/requests", component : AdvisorRequests, canActivate: [roleGuard], data: {role: 'ADVISOR'}},
  {path : "advisor/dashboard", component : AdvisorDashboard, canActivate: [roleGuard], data: {role: 'ADVISOR'}},
  {path : "forbidden", component : Forbidden}
];
